package com.campus.learning.space.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.learning.space.common.AuthUser;
import com.campus.learning.space.common.LoginUserContext;
import com.campus.learning.space.common.ResultCode;
import com.campus.learning.space.dto.AdjustEquipmentStockRequest;
import com.campus.learning.space.dto.CreateEquipmentRequest;
import com.campus.learning.space.dto.UpdateEquipmentRequest;
import com.campus.learning.space.entity.Equipment;
import com.campus.learning.space.entity.EquipmentStockLog;
import com.campus.learning.space.entity.OperationLog;
import com.campus.learning.space.exception.BusinessException;
import com.campus.learning.space.mapper.EquipmentMapper;
import com.campus.learning.space.mapper.EquipmentStockLogMapper;
import com.campus.learning.space.mapper.OperationLogMapper;
import com.campus.learning.space.service.EquipmentService;
import com.campus.learning.space.vo.EquipmentVo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 设备台账实现。
 *
 * 设备不允许物理删除，只能通过 OPEN / PAUSED 控制是否可借；
 * 库存调整只变更 total_qty 与 available_qty，并用条件更新保证非负与等式。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EquipmentServiceImpl implements EquipmentService {

    private static final String STATUS_OPEN = "OPEN";
    private static final String STATUS_PAUSED = "PAUSED";
    private static final Set<String> EQUIPMENT_STATUSES = Set.of(STATUS_OPEN, STATUS_PAUSED);
    private static final Map<String, String> STATUS_TEXTS = Map.of(
            STATUS_OPEN, "开放",
            STATUS_PAUSED, "已暂停");

    private static final String BIZ_TYPE = "EQUIPMENT";
    private static final String CHANGE_ADJUST = "ADJUST";

    private final EquipmentMapper equipmentMapper;
    private final EquipmentStockLogMapper stockLogMapper;
    private final OperationLogMapper operationLogMapper;

    @Override
    public List<EquipmentVo> list(String category, String status, String keyword) {
        // 设备目录只要求登录，不限制角色
        requireLogin();
        String categoryFilter = trimToNull(category);
        String statusFilter = trimToNull(status);
        String keywordFilter = trimToNull(keyword);
        if (statusFilter != null && !EQUIPMENT_STATUSES.contains(statusFilter)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "不支持的设备状态: " + statusFilter);
        }

        List<Equipment> rows = equipmentMapper.selectList(Wrappers.<Equipment>lambdaQuery()
                .eq(categoryFilter != null, Equipment::getCategory, categoryFilter)
                .eq(statusFilter != null, Equipment::getStatus, statusFilter)
                .and(keywordFilter != null, wrapper -> wrapper
                        .like(Equipment::getName, keywordFilter)
                        .or()
                        .like(Equipment::getCategory, keywordFilter)
                        .or()
                        .like(Equipment::getPickupLocation, keywordFilter))
                .orderByAsc(Equipment::getCategory)
                .orderByAsc(Equipment::getName));
        return rows.stream().map(this::toVo).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EquipmentVo create(CreateEquipmentRequest request) {
        AuthUser admin = requireAdmin("仅管理员可以新增设备");
        String name = trimToNull(request.getName());
        String category = trimToNull(request.getCategory());
        String pickupLocation = trimToNull(request.getPickupLocation());
        int totalQty = request.getTotalQty();

        Equipment equipment = new Equipment();
        equipment.setName(name);
        equipment.setCategory(category);
        equipment.setTotalQty(totalQty);
        equipment.setAvailableQty(totalQty);
        equipment.setLockedQty(0);
        equipment.setBorrowedQty(0);
        equipment.setRepairingQty(0);
        equipment.setPickupLocation(pickupLocation);
        equipment.setStatus(STATUS_OPEN);
        equipmentMapper.insert(equipment);

        writeLog(admin.userId(), "EQUIPMENT_CREATE", equipment.getId(),
                "新增设备：" + name + "（" + category + "），总数 " + totalQty);
        return toVo(equipmentMapper.selectById(equipment.getId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EquipmentVo update(Long id, UpdateEquipmentRequest request) {
        AuthUser admin = requireAdmin("仅管理员可以编辑设备");
        Equipment equipment = equipmentMapper.selectByIdForUpdate(id);
        if (equipment == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "设备不存在");
        }
        String status = trimToNull(request.getStatus());
        if (status == null || !EQUIPMENT_STATUSES.contains(status)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "不支持的设备状态");
        }

        String name = trimToNull(request.getName());
        String category = trimToNull(request.getCategory());
        String pickupLocation = trimToNull(request.getPickupLocation());
        equipmentMapper.update(null, Wrappers.<Equipment>lambdaUpdate()
                .eq(Equipment::getId, id)
                .set(Equipment::getName, name)
                .set(Equipment::getCategory, category)
                .set(Equipment::getPickupLocation, pickupLocation)
                .set(Equipment::getStatus, status));

        writeLog(admin.userId(), "EQUIPMENT_UPDATE", id,
                "编辑设备：" + name + "，状态 " + status);
        return toVo(equipmentMapper.selectById(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EquipmentVo adjustStock(Long id, AdjustEquipmentStockRequest request) {
        AuthUser admin = requireAdmin("仅管理员可以调整库存");
        int delta = request.getDelta();
        if (delta == 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "调整数量不能为 0");
        }
        Equipment equipment = equipmentMapper.selectByIdForUpdate(id);
        if (equipment == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "设备不存在");
        }

        int updated = equipmentMapper.adjustStock(id, delta);
        if (updated == 0) {
            throw new BusinessException(ResultCode.CONFLICT,
                    "库存调整失败：总库存至少为 1，且可用数量不能为负");
        }

        Equipment after = equipmentMapper.selectById(id);
        EquipmentStockLog logRow = new EquipmentStockLog();
        logRow.setEquipmentId(id);
        logRow.setBorrowId(null);
        logRow.setChangeType(CHANGE_ADJUST);
        logRow.setQuantity(delta);
        logRow.setAvailableAfter(after.getAvailableQty());
        logRow.setLockedAfter(after.getLockedQty());
        logRow.setBorrowedAfter(after.getBorrowedQty());
        logRow.setRepairingAfter(after.getRepairingQty());
        logRow.setOperatorId(admin.userId());
        stockLogMapper.insert(logRow);

        writeLog(admin.userId(), "EQUIPMENT_STOCK_ADJUST", id,
                "库存调整：" + (delta > 0 ? "+" : "") + delta
                        + "，调整后总数 " + after.getTotalQty()
                        + "，可用 " + after.getAvailableQty());
        return toVo(after);
    }

    private EquipmentVo toVo(Equipment equipment) {
        EquipmentVo vo = new EquipmentVo();
        vo.setId(equipment.getId());
        vo.setName(equipment.getName());
        vo.setCategory(equipment.getCategory());
        vo.setTotalQty(equipment.getTotalQty());
        vo.setAvailableQty(equipment.getAvailableQty());
        vo.setLockedQty(equipment.getLockedQty());
        vo.setBorrowedQty(equipment.getBorrowedQty());
        vo.setRepairingQty(equipment.getRepairingQty());
        vo.setPickupLocation(equipment.getPickupLocation());
        vo.setStatus(equipment.getStatus());
        vo.setStatusText(STATUS_TEXTS.getOrDefault(equipment.getStatus(), equipment.getStatus()));
        return vo;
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

    private AuthUser requireAdmin(String message) {
        AuthUser authUser = requireLogin();
        if (!"ADMIN".equals(authUser.roleCode())) {
            throw new BusinessException(ResultCode.FORBIDDEN, message);
        }
        return authUser;
    }
}
