package com.campus.learning.space.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.learning.space.common.AuthUser;
import com.campus.learning.space.common.LoginUserContext;
import com.campus.learning.space.common.ResultCode;
import com.campus.learning.space.dto.ApplyEquipmentBorrowRequest;
import com.campus.learning.space.dto.ReturnEquipmentBorrowRequest;
import com.campus.learning.space.dto.ReviewEquipmentBorrowRequest;
import com.campus.learning.space.entity.Equipment;
import com.campus.learning.space.entity.EquipmentBorrow;
import com.campus.learning.space.entity.EquipmentStockLog;
import com.campus.learning.space.entity.OperationLog;
import com.campus.learning.space.entity.SysConfig;
import com.campus.learning.space.exception.BusinessException;
import com.campus.learning.space.mapper.EquipmentBorrowMapper;
import com.campus.learning.space.mapper.EquipmentMapper;
import com.campus.learning.space.mapper.EquipmentStockLogMapper;
import com.campus.learning.space.mapper.OperationLogMapper;
import com.campus.learning.space.mapper.SysConfigMapper;
import com.campus.learning.space.mapper.SystemMapper;
import com.campus.learning.space.service.EquipmentBorrowService;
import com.campus.learning.space.service.NotificationService;
import com.campus.learning.space.vo.EquipmentBorrowVo;
import com.campus.learning.space.vo.EquipmentStockLogVo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 设备借用实现。
 *
 * 并发控制：
 * 1. 申请时先锁设备行，串行化「同一设备 + 同一用户」的重复申请判断；
 * 2. 审核、取消、领取、归还都先对借用单 SELECT ... FOR UPDATE，再对设备做条件 UPDATE；
 * 3. 条件更新影响行数为 0 时抛 409，事务回滚，借用单保持原状态。
 *
 * 所有库存变化都写 equipment_stock_log，记录变化后的四类数量。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EquipmentBorrowServiceImpl implements EquipmentBorrowService {

    private static final String STATUS_PENDING = "PENDING";
    private static final String STATUS_APPROVED = "APPROVED";
    private static final String STATUS_REJECTED = "REJECTED";
    private static final String STATUS_CANCELLED = "CANCELLED";
    private static final String STATUS_EXPIRED = "EXPIRED";
    private static final String STATUS_BORROWED = "BORROWED";
    private static final String STATUS_RETURNED = "RETURNED";

    private static final Set<String> STATUSES = Set.of(
            STATUS_PENDING, STATUS_APPROVED, STATUS_REJECTED, STATUS_CANCELLED,
            STATUS_EXPIRED, STATUS_BORROWED, STATUS_RETURNED);
    private static final Set<String> ACTIVE_STATUSES = Set.of(
            STATUS_PENDING, STATUS_APPROVED, STATUS_BORROWED);

    private static final Map<String, String> STATUS_TEXTS = Map.of(
            STATUS_PENDING, "待审核",
            STATUS_APPROVED, "待领取",
            STATUS_REJECTED, "已驳回",
            STATUS_CANCELLED, "已取消",
            STATUS_EXPIRED, "已过期",
            STATUS_BORROWED, "借用中",
            STATUS_RETURNED, "已归还");

    private static final Map<String, String> CHANGE_TEXTS = Map.of(
            "LOCK", "锁定库存",
            "RELEASE_LOCK", "释放锁定",
            "PICKUP", "领取",
            "RETURN", "归还",
            "ADJUST", "库存调整",
            "TO_REPAIR", "转维修",
            "RESTORE", "维修恢复");

    private static final String EQUIPMENT_OPEN = "OPEN";
    private static final String BIZ_TYPE = "EQUIPMENT_BORROW";

    private static final String CONFIG_DEFAULT_DAYS = "equipment_default_days";
    private static final String CONFIG_PENDING_HOURS = "borrow_pending_hours";
    private static final int FALLBACK_DAYS = 7;
    private static final int FALLBACK_PENDING_HOURS = 24;

    private final EquipmentMapper equipmentMapper;
    private final EquipmentBorrowMapper borrowMapper;
    private final EquipmentStockLogMapper stockLogMapper;
    private final OperationLogMapper operationLogMapper;
    private final SysConfigMapper sysConfigMapper;
    private final SystemMapper systemMapper;
    private final NotificationService notificationService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EquipmentBorrowVo apply(Long equipmentId, ApplyEquipmentBorrowRequest request) {
        AuthUser applicant = requireApplicant("仅学生和教师可以申请借用设备");
        int quantity = request.getQuantity();

        // 锁设备行：同一设备的申请串行化，保证重复申请判断可靠
        Equipment equipment = equipmentMapper.selectByIdForUpdate(equipmentId);
        if (equipment == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "设备不存在");
        }
        if (!EQUIPMENT_OPEN.equals(equipment.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "设备已暂停，暂不可申请");
        }
        if (quantity < 1) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "借用数量至少为 1");
        }
        if (quantity > equipment.getAvailableQty()) {
            throw new BusinessException(ResultCode.CONFLICT, "可借数量不足，当前可用 "
                    + equipment.getAvailableQty());
        }

        Long activeCount = borrowMapper.selectCount(Wrappers.<EquipmentBorrow>lambdaQuery()
                .eq(EquipmentBorrow::getApplicantId, applicant.userId())
                .eq(EquipmentBorrow::getEquipmentId, equipmentId)
                .in(EquipmentBorrow::getStatus, ACTIVE_STATUSES));
        if (activeCount != null && activeCount > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "你已有该设备的借用申请正在进行中");
        }

        EquipmentBorrow row = new EquipmentBorrow();
        row.setEquipmentId(equipmentId);
        row.setApplicantId(applicant.userId());
        row.setQuantity(quantity);
        row.setStatus(STATUS_PENDING);
        row.setOverdueFlag(0);
        borrowMapper.insert(row);

        writeLog(applicant.userId(), "EQUIPMENT_BORROW_APPLY", row.getId(),
                "申请设备「" + equipment.getName() + "」×" + quantity);
        return detailFor(row.getId(), applicant.userId(), false);
    }

    @Override
    public List<EquipmentBorrowVo> listMine(String status) {
        AuthUser applicant = requireApplicant("仅学生和教师可以查看本人的借用记录");
        String statusFilter = validateStatus(status);
        LocalDateTime now = systemMapper.selectNow();
        List<EquipmentBorrowVo> rows = borrowMapper.selectMine(applicant.userId(), statusFilter);
        rows.forEach(vo -> decorate(vo, now, true));
        return rows;
    }

    @Override
    public List<EquipmentBorrowVo> listForAdmin(String status, String keyword, Boolean overdueOnly) {
        requireAdmin("仅管理员可以查看借用记录");
        String statusFilter = validateStatus(status);
        LocalDateTime now = systemMapper.selectNow();
        List<EquipmentBorrowVo> rows = borrowMapper.selectAdminList(
                statusFilter, trimToNull(keyword), overdueOnly);
        rows.forEach(vo -> decorate(vo, now, false));
        return rows;
    }

    @Override
    public EquipmentBorrowVo detail(Long id) {
        AuthUser user = requireLogin();
        boolean admin = "ADMIN".equals(user.roleCode());
        EquipmentBorrowVo vo = borrowMapper.selectDetail(id);
        if (vo == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "借用记录不存在");
        }
        if (!admin && !user.userId().equals(vo.getApplicantId())) {
            // 非本人、非管理员统一返回不存在，避免暴露他人记录
            throw new BusinessException(ResultCode.NOT_FOUND, "借用记录不存在");
        }

        LocalDateTime now = systemMapper.selectNow();
        decorate(vo, now, !admin);
        if (admin) {
            List<EquipmentStockLogVo> logs = stockLogMapper.selectByBorrowId(id);
            logs.forEach(item -> item.setChangeTypeText(
                    CHANGE_TEXTS.getOrDefault(item.getChangeType(), item.getChangeType())));
            vo.setStockLogs(logs);
        }
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EquipmentBorrowVo cancel(Long id) {
        AuthUser applicant = requireApplicant("仅学生和教师可以取消借用申请");
        EquipmentBorrow borrow = borrowMapper.selectByIdForUpdate(id);
        if (borrow == null || !applicant.userId().equals(borrow.getApplicantId())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "借用记录不存在");
        }
        LocalDateTime now = systemMapper.selectNow();

        if (STATUS_PENDING.equals(borrow.getStatus())) {
            int updated = borrowMapper.update(null, Wrappers.<EquipmentBorrow>lambdaUpdate()
                    .eq(EquipmentBorrow::getId, id)
                    .eq(EquipmentBorrow::getStatus, STATUS_PENDING)
                    .set(EquipmentBorrow::getStatus, STATUS_CANCELLED));
            if (updated == 0) {
                throw new BusinessException(ResultCode.CONFLICT, "该申请状态已变化，请刷新后重试");
            }
            writeLog(applicant.userId(), "EQUIPMENT_BORROW_CANCEL", id, "取消待审核申请");
        } else if (STATUS_APPROVED.equals(borrow.getStatus())) {
            if (borrow.getLockExpireTime() != null && !borrow.getLockExpireTime().isAfter(now)) {
                throw new BusinessException(ResultCode.CONFLICT, "该申请已过期，无法取消");
            }
            int stock = equipmentMapper.releaseLock(borrow.getEquipmentId(), borrow.getQuantity());
            if (stock == 0) {
                throw new BusinessException(ResultCode.CONFLICT, "锁定库存异常，取消失败");
            }
            int updated = borrowMapper.update(null, Wrappers.<EquipmentBorrow>lambdaUpdate()
                    .eq(EquipmentBorrow::getId, id)
                    .eq(EquipmentBorrow::getStatus, STATUS_APPROVED)
                    .set(EquipmentBorrow::getStatus, STATUS_CANCELLED));
            if (updated == 0) {
                throw new BusinessException(ResultCode.CONFLICT, "该申请状态已变化，请刷新后重试");
            }
            Equipment after = equipmentMapper.selectById(borrow.getEquipmentId());
            insertStockLog(after, id, "RELEASE_LOCK", borrow.getQuantity(), applicant.userId());
            writeLog(applicant.userId(), "EQUIPMENT_BORROW_CANCEL", id,
                    "取消待领取申请，释放锁定库存 ×" + borrow.getQuantity());
        } else {
            throw new BusinessException(ResultCode.CONFLICT, "当前状态不可取消");
        }

        return detailFor(id, applicant.userId(), false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EquipmentBorrowVo review(Long id, ReviewEquipmentBorrowRequest request) {
        AuthUser admin = requireAdmin("仅管理员可以审核借用申请");
        EquipmentBorrow borrow = borrowMapper.selectByIdForUpdate(id);
        if (borrow == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "借用记录不存在");
        }
        if (!STATUS_PENDING.equals(borrow.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "该申请已处理，不能重复审核");
        }
        LocalDateTime now = systemMapper.selectNow();

        if (Boolean.TRUE.equals(request.getApproved())) {
            Equipment equipment = equipmentMapper.selectById(borrow.getEquipmentId());
            if (equipment == null) {
                throw new BusinessException(ResultCode.NOT_FOUND, "设备不存在");
            }
            if (!EQUIPMENT_OPEN.equals(equipment.getStatus())) {
                throw new BusinessException(ResultCode.CONFLICT, "设备已暂停，无法审核通过");
            }
            int stock = equipmentMapper.lockStock(borrow.getEquipmentId(), borrow.getQuantity());
            if (stock == 0) {
                throw new BusinessException(ResultCode.CONFLICT, "可用库存不足，审核失败");
            }
            int hours = configInt(CONFIG_PENDING_HOURS, FALLBACK_PENDING_HOURS);
            LocalDateTime lockExpireTime = now.plusHours(hours);
            int updated = borrowMapper.update(null, Wrappers.<EquipmentBorrow>lambdaUpdate()
                    .eq(EquipmentBorrow::getId, id)
                    .eq(EquipmentBorrow::getStatus, STATUS_PENDING)
                    .set(EquipmentBorrow::getStatus, STATUS_APPROVED)
                    .set(EquipmentBorrow::getReviewerId, admin.userId())
                    .set(EquipmentBorrow::getReviewTime, now)
                    .set(EquipmentBorrow::getLockExpireTime, lockExpireTime));
            if (updated == 0) {
                throw new BusinessException(ResultCode.CONFLICT, "该申请状态已变化，请刷新后重试");
            }
            Equipment after = equipmentMapper.selectById(borrow.getEquipmentId());
            insertStockLog(after, id, "LOCK", borrow.getQuantity(), admin.userId());
            writeLog(admin.userId(), "EQUIPMENT_BORROW_REVIEW", id,
                    "审核通过，设备「" + equipment.getName() + "」×" + borrow.getQuantity()
                            + "，锁定至 " + lockExpireTime);
            notificationService.createBusinessNotification(
                    borrow.getApplicantId(), "AUDIT", "设备借用审核通过",
                    "您借用的设备「" + equipment.getName() + "」×" + borrow.getQuantity()
                            + " 已通过审核，请在锁定时间内领取。",
                    BIZ_TYPE, id);
        } else {
            int updated = borrowMapper.update(null, Wrappers.<EquipmentBorrow>lambdaUpdate()
                    .eq(EquipmentBorrow::getId, id)
                    .eq(EquipmentBorrow::getStatus, STATUS_PENDING)
                    .set(EquipmentBorrow::getStatus, STATUS_REJECTED)
                    .set(EquipmentBorrow::getReviewerId, admin.userId())
                    .set(EquipmentBorrow::getReviewTime, now));
            if (updated == 0) {
                throw new BusinessException(ResultCode.CONFLICT, "该申请状态已变化，请刷新后重试");
            }
            String remark = trimToNull(request.getRemark());
            writeLog(admin.userId(), "EQUIPMENT_BORROW_REJECT", id,
                    remark == null ? "审核驳回" : "审核驳回：" + remark);
            notificationService.createBusinessNotification(
                    borrow.getApplicantId(), "AUDIT", "设备借用已驳回",
                    "您提交的设备借用申请 #" + id + " 已被驳回"
                            + (remark == null ? "。" : "：" + remark),
                    BIZ_TYPE, id);
        }

        return detailFor(id, admin.userId(), true);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EquipmentBorrowVo pickup(Long id) {
        AuthUser admin = requireAdmin("仅管理员可以办理领取登记");
        EquipmentBorrow borrow = borrowMapper.selectByIdForUpdate(id);
        if (borrow == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "借用记录不存在");
        }
        if (!STATUS_APPROVED.equals(borrow.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "当前状态不可领取");
        }
        LocalDateTime now = systemMapper.selectNow();
        if (borrow.getLockExpireTime() != null && !borrow.getLockExpireTime().isAfter(now)) {
            throw new BusinessException(ResultCode.CONFLICT, "该申请已过期，请通知申请人重新申请");
        }

        int stock = equipmentMapper.pickupStock(borrow.getEquipmentId(), borrow.getQuantity());
        if (stock == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "锁定库存异常，领取失败");
        }
        int days = configInt(CONFIG_DEFAULT_DAYS, FALLBACK_DAYS);
        LocalDateTime dueTime = now.plusDays(days);
        int updated = borrowMapper.update(null, Wrappers.<EquipmentBorrow>lambdaUpdate()
                .eq(EquipmentBorrow::getId, id)
                .eq(EquipmentBorrow::getStatus, STATUS_APPROVED)
                .set(EquipmentBorrow::getStatus, STATUS_BORROWED)
                .set(EquipmentBorrow::getPickupTime, now)
                .set(EquipmentBorrow::getPickupAdminId, admin.userId())
                .set(EquipmentBorrow::getDueTime, dueTime));
        if (updated == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "该申请状态已变化，请刷新后重试");
        }

        Equipment after = equipmentMapper.selectById(borrow.getEquipmentId());
        insertStockLog(after, id, "PICKUP", borrow.getQuantity(), admin.userId());
        writeLog(admin.userId(), "EQUIPMENT_BORROW_PICKUP", id,
                "领取登记，数量 " + borrow.getQuantity() + "，应还时间 " + dueTime);

        return detailFor(id, admin.userId(), true);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EquipmentBorrowVo returnEquipment(Long id, ReturnEquipmentBorrowRequest request) {
        AuthUser admin = requireAdmin("仅管理员可以办理归还验收");
        EquipmentBorrow borrow = borrowMapper.selectByIdForUpdate(id);
        if (borrow == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "借用记录不存在");
        }
        if (!STATUS_BORROWED.equals(borrow.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "当前状态不可归还");
        }

        int stock = equipmentMapper.returnStock(borrow.getEquipmentId(), borrow.getQuantity());
        if (stock == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "借出库存异常，归还失败");
        }
        LocalDateTime now = systemMapper.selectNow();
        String remark = trimToNull(request == null ? null : request.getRemark());
        int updated = borrowMapper.update(null, Wrappers.<EquipmentBorrow>lambdaUpdate()
                .eq(EquipmentBorrow::getId, id)
                .eq(EquipmentBorrow::getStatus, STATUS_BORROWED)
                .set(EquipmentBorrow::getStatus, STATUS_RETURNED)
                .set(EquipmentBorrow::getReturnTime, now)
                .set(EquipmentBorrow::getReturnAdminId, admin.userId())
                .set(EquipmentBorrow::getReturnRemark, remark));
        if (updated == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "该申请状态已变化，请刷新后重试");
        }

        Equipment after = equipmentMapper.selectById(borrow.getEquipmentId());
        insertStockLog(after, id, "RETURN", borrow.getQuantity(), admin.userId());
        writeLog(admin.userId(), "EQUIPMENT_BORROW_RETURN", id,
                "归还验收，数量 " + borrow.getQuantity()
                        + (remark == null ? "" : "，验收说明：" + remark));

        return detailFor(id, admin.userId(), true);
    }

    private EquipmentBorrowVo detailFor(Long id, Long operatorId, boolean admin) {
        EquipmentBorrowVo vo = borrowMapper.selectDetail(id);
        if (vo == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "借用记录不存在");
        }
        decorate(vo, systemMapper.selectNow(), !admin);
        if (admin) {
            List<EquipmentStockLogVo> logs = stockLogMapper.selectByBorrowId(id);
            logs.forEach(item -> item.setChangeTypeText(
                    CHANGE_TEXTS.getOrDefault(item.getChangeType(), item.getChangeType())));
            vo.setStockLogs(logs);
        }
        return vo;
    }

    private void decorate(EquipmentBorrowVo vo, LocalDateTime now, boolean owner) {
        vo.setStatusText(STATUS_TEXTS.getOrDefault(vo.getStatus(), vo.getStatus()));
        boolean overdue = Integer.valueOf(1).equals(vo.getOverdueFlag())
                || (STATUS_BORROWED.equals(vo.getStatus())
                && vo.getDueTime() != null
                && vo.getDueTime().isBefore(now));
        vo.setOverdue(overdue);

        if (owner) {
            boolean canCancel = STATUS_PENDING.equals(vo.getStatus())
                    || (STATUS_APPROVED.equals(vo.getStatus())
                    && (vo.getLockExpireTime() == null || vo.getLockExpireTime().isAfter(now)));
            vo.setCanCancel(canCancel);
            vo.setCanReview(false);
            vo.setCanPickup(false);
            vo.setCanReturn(false);
        } else {
            vo.setCanCancel(false);
            vo.setCanReview(STATUS_PENDING.equals(vo.getStatus()));
            vo.setCanPickup(STATUS_APPROVED.equals(vo.getStatus())
                    && (vo.getLockExpireTime() == null || vo.getLockExpireTime().isAfter(now)));
            vo.setCanReturn(STATUS_BORROWED.equals(vo.getStatus()));
        }
    }

    private void insertStockLog(Equipment equipment, Long borrowId, String changeType,
                                int quantity, Long operatorId) {
        EquipmentStockLog logRow = new EquipmentStockLog();
        logRow.setEquipmentId(equipment.getId());
        logRow.setBorrowId(borrowId);
        logRow.setChangeType(changeType);
        logRow.setQuantity(quantity);
        logRow.setAvailableAfter(equipment.getAvailableQty());
        logRow.setLockedAfter(equipment.getLockedQty());
        logRow.setBorrowedAfter(equipment.getBorrowedQty());
        logRow.setRepairingAfter(equipment.getRepairingQty());
        logRow.setOperatorId(operatorId);
        stockLogMapper.insert(logRow);
    }

    private int configInt(String key, int fallback) {
        SysConfig config = sysConfigMapper.selectById(key);
        if (config == null || config.getConfigValue() == null) {
            return fallback;
        }
        try {
            int value = Integer.parseInt(config.getConfigValue().trim());
            return value > 0 ? value : fallback;
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private String validateStatus(String status) {
        String value = trimToNull(status);
        if (value != null && !STATUSES.contains(value)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "不支持的借用状态: " + value);
        }
        return value;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private void writeLog(Long operatorId, String action, Long bizId, String detail) {
        OperationLog logRow = new OperationLog();
        logRow.setOperatorId(operatorId);
        logRow.setAction(action);
        logRow.setBizType(BIZ_TYPE);
        logRow.setBizId(bizId);
        logRow.setDetail(detail != null && detail.length() > 500 ? detail.substring(0, 500) : detail);
        operationLogMapper.insert(logRow);
    }

    private AuthUser requireLogin() {
        AuthUser authUser = LoginUserContext.get();
        if (authUser == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "未登录");
        }
        return authUser;
    }

    private AuthUser requireApplicant(String message) {
        AuthUser authUser = requireLogin();
        if (!"STUDENT".equals(authUser.roleCode()) && !"TEACHER".equals(authUser.roleCode())) {
            throw new BusinessException(ResultCode.FORBIDDEN, message);
        }
        return authUser;
    }

    private AuthUser requireAdmin(String message) {
        AuthUser authUser = requireLogin();
        if (!"ADMIN".equals(authUser.roleCode())) {
            throw new BusinessException(ResultCode.FORBIDDEN, message);
        }
        return authUser;
    }
}
