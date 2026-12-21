package com.campus.learning.space.service.impl;

import com.campus.learning.space.common.AuthUser;
import com.campus.learning.space.common.LoginUserContext;
import com.campus.learning.space.common.ResultCode;
import com.campus.learning.space.dto.CreateRepairRequest;
import com.campus.learning.space.dto.RepairActionRequest;
import com.campus.learning.space.dto.RepairNoteRequest;
import com.campus.learning.space.entity.OperationLog;
import com.campus.learning.space.entity.RepairProgress;
import com.campus.learning.space.entity.RepairTicket;
import com.campus.learning.space.exception.BusinessException;
import com.campus.learning.space.mapper.OperationLogMapper;
import com.campus.learning.space.mapper.RepairProgressMapper;
import com.campus.learning.space.mapper.RepairQueryMapper;
import com.campus.learning.space.mapper.RepairTicketMapper;
import com.campus.learning.space.mapper.SystemMapper;
import com.campus.learning.space.service.NotificationService;
import com.campus.learning.space.service.RepairService;
import com.campus.learning.space.vo.RepairProgressVo;
import com.campus.learning.space.vo.RepairStatsVo;
import com.campus.learning.space.vo.RepairStatusCountVo;
import com.campus.learning.space.vo.RepairTargetVo;
import com.campus.learning.space.vo.RepairTicketVo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 报修管理实现。
 *
 * 关键约束：
 * 1. 不新增字段、不暂停资源、不写附件；关键状态变更写个人通知；
 * 2. 管理端状态流转使用行锁 + 带原状态的条件更新；
 * 3. 状态更新、进度追加、操作日志在同一事务；
 * 4. 所有业务时间来自数据库时钟。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RepairServiceImpl implements RepairService {

    private static final String STATUS_PENDING = "PENDING";
    private static final String STATUS_PROCESSING = "PROCESSING";
    private static final String STATUS_DONE = "DONE";
    private static final String STATUS_CLOSED = "CLOSED";

    private static final String TARGET_ROOM = "ROOM";
    private static final String TARGET_SEAT = "SEAT";
    private static final String TARGET_EQUIPMENT = "EQUIPMENT";

    private static final Set<String> STATUSES = Set.of(
            STATUS_PENDING, STATUS_PROCESSING, STATUS_DONE, STATUS_CLOSED);
    private static final Set<String> TARGET_TYPES = Set.of(
            TARGET_ROOM, TARGET_SEAT, TARGET_EQUIPMENT);

    private static final Map<String, String> STATUS_TEXTS = Map.of(
            STATUS_PENDING, "待受理",
            STATUS_PROCESSING, "处理中",
            STATUS_DONE, "已完成",
            STATUS_CLOSED, "已关闭");
    private static final Map<String, String> TARGET_TEXTS = Map.of(
            TARGET_ROOM, "房间",
            TARGET_SEAT, "座位",
            TARGET_EQUIPMENT, "设备");

    private static final String BIZ_TICKET = "REPAIR_TICKET";

    private final RepairTicketMapper repairTicketMapper;
    private final RepairProgressMapper repairProgressMapper;
    private final RepairQueryMapper repairQueryMapper;
    private final OperationLogMapper operationLogMapper;
    private final SystemMapper systemMapper;
    private final NotificationService notificationService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RepairTicketVo create(CreateRepairRequest request) {
        AuthUser reporter = requireOwner("仅学生和教师可以提交报修");
        String targetType = normalizeTargetType(request.getTargetType());
        RepairTargetVo target = loadTarget(targetType, request.getTargetId());

        Integer quantity = null;
        if (TARGET_EQUIPMENT.equals(targetType)) {
            Integer requested = request.getQuantity();
            if (requested == null || requested < 1) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "设备报修数量必须大于 0");
            }
            if (target.getTotalQty() != null && requested > target.getTotalQty()) {
                throw new BusinessException(ResultCode.BAD_REQUEST,
                        "设备报修数量不能超过台账总数 " + target.getTotalQty());
            }
            quantity = requested;
        }

        String description = request.getDescription() == null ? "" : request.getDescription().trim();
        if (description.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请填写问题说明");
        }
        if (description.length() > 1000) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "问题说明最多 1000 字");
        }

        LocalDateTime now = systemMapper.selectNow();
        RepairTicket ticket = new RepairTicket();
        ticket.setReporterId(reporter.userId());
        ticket.setTargetType(targetType);
        ticket.setTargetId(target.getId());
        ticket.setQuantity(quantity);
        ticket.setDescription(description);
        ticket.setStatus(STATUS_PENDING);
        ticket.setPauseResource(0);
        ticket.setCreatedAt(now);
        ticket.setUpdatedAt(now);
        repairTicketMapper.insert(ticket);

        insertProgress(ticket.getId(), reporter.userId(), STATUS_PENDING, "提交报修", now);
        return buildDetail(ticket.getId());
    }

    @Override
    public List<RepairTicketVo> myTickets(String status, String targetType) {
        AuthUser user = requireOwner("仅学生和教师可以查看本人报修");
        String normalizedStatus = normalizeStatus(status);
        String normalizedType = normalizeTargetTypeOrNull(targetType);
        List<RepairTicketVo> tickets = repairQueryMapper.selectTickets(
                user.userId(), normalizedStatus, normalizedType, null, null, null);
        decorate(tickets);
        return tickets;
    }

    @Override
    public RepairTicketVo detail(Long id) {
        AuthUser user = requireLogin();
        RepairTicketVo ticket = repairQueryMapper.selectTicketById(id);
        if (ticket == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "报修工单不存在");
        }
        if (!isAdmin(user) && !user.userId().equals(ticket.getReporterId())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "报修工单不存在");
        }
        decorate(List.of(ticket));
        ticket.setProgressList(loadProgress(id));
        return ticket;
    }

    @Override
    public List<RepairTicketVo> adminTickets(String status, String targetType,
                                             String keyword, String startDate, String endDate) {
        requireAdmin("仅管理员可以查看全部报修");
        String normalizedStatus = normalizeStatus(status);
        String normalizedType = normalizeTargetTypeOrNull(targetType);
        String normalizedKeyword = trimToNull(keyword);
        String normalizedStart = validateDate(startDate, "开始日期");
        String normalizedEnd = validateDate(endDate, "结束日期");
        if (normalizedStart != null && normalizedEnd != null && normalizedStart.compareTo(normalizedEnd) > 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "开始日期不能晚于结束日期");
        }
        List<RepairTicketVo> tickets = repairQueryMapper.selectTickets(
                null, normalizedStatus, normalizedType, normalizedKeyword, normalizedStart, normalizedEnd);
        decorate(tickets);
        return tickets;
    }

    @Override
    public RepairStatsVo adminStats(String targetType, String keyword, String startDate, String endDate) {
        requireAdmin("仅管理员可以查看报修统计");
        String normalizedType = normalizeTargetTypeOrNull(targetType);
        String normalizedKeyword = trimToNull(keyword);
        String normalizedStart = validateDate(startDate, "开始日期");
        String normalizedEnd = validateDate(endDate, "结束日期");
        if (normalizedStart != null && normalizedEnd != null && normalizedStart.compareTo(normalizedEnd) > 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "开始日期不能晚于结束日期");
        }
        List<RepairStatusCountVo> rows = repairQueryMapper.selectStatusCounts(
                normalizedType, normalizedKeyword, normalizedStart, normalizedEnd);
        RepairStatsVo stats = new RepairStatsVo();
        long total = 0L;
        for (RepairStatusCountVo row : rows) {
            long count = row.getTotal() == null ? 0L : row.getTotal();
            total += count;
            switch (row.getStatus()) {
                case STATUS_PENDING -> stats.setPendingCount(count);
                case STATUS_PROCESSING -> stats.setProcessingCount(count);
                case STATUS_DONE -> stats.setDoneCount(count);
                case STATUS_CLOSED -> stats.setClosedCount(count);
                default -> log.warn("未知报修状态: {}", row.getStatus());
            }
        }
        stats.setTotalCount(total);
        return stats;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RepairTicketVo accept(Long id, RepairActionRequest request) {
        AuthUser admin = requireAdmin("仅管理员可以受理报修");
        RepairTicket ticket = lockTicket(id);

        if (!STATUS_PENDING.equals(ticket.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "当前工单状态不能受理");
        }
        LocalDateTime now = systemMapper.selectNow();
        int rows = repairTicketMapper.accept(id, admin.userId(), now);
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "工单状态已变化，请刷新后重试");
        }
        String remark = trimToNull(request == null ? null : request.getRemark());
        if (remark == null) {
            remark = "管理员已受理";
        }
        insertProgress(id, admin.userId(), STATUS_PROCESSING, remark, now);
        writeLog(admin.userId(), "REPAIR_ACCEPT", id, "受理工单：" + remark);
        notificationService.createBusinessNotification(
                ticket.getReporterId(), "REPAIR", "报修工单已受理",
                "您的报修工单 #" + id + " 已受理：" + remark,
                BIZ_TICKET, id);
        return buildDetail(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RepairTicketVo addNote(Long id, RepairNoteRequest request) {
        AuthUser admin = requireAdmin("仅管理员可以追加处理说明");
        RepairTicket ticket = lockTicket(id);

        if (!STATUS_PENDING.equals(ticket.getStatus()) && !STATUS_PROCESSING.equals(ticket.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "当前工单状态不能追加处理说明");
        }
        String remark = trimToNull(request == null ? null : request.getRemark());
        if (remark == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请填写处理说明");
        }
        LocalDateTime now = systemMapper.selectNow();
        int rows = repairTicketMapper.touch(id, now);
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "工单状态已变化，请刷新后重试");
        }
        insertProgress(id, admin.userId(), ticket.getStatus(), remark, now);
        writeLog(admin.userId(), "REPAIR_NOTE", id, "追加处理说明：" + remark);
        return buildDetail(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RepairTicketVo complete(Long id, RepairActionRequest request) {
        AuthUser admin = requireAdmin("仅管理员可以完成维修");
        RepairTicket ticket = lockTicket(id);

        if (!STATUS_PROCESSING.equals(ticket.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "只有处理中的工单可以完成");
        }
        String result = trimToNull(request == null ? null : request.getRemark());
        if (result == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请填写维修处理结果");
        }
        LocalDateTime now = systemMapper.selectNow();
        int rows = repairTicketMapper.complete(id, now);
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "工单状态已变化，请刷新后重试");
        }
        insertProgress(id, admin.userId(), STATUS_DONE, result, now);
        writeLog(admin.userId(), "REPAIR_DONE", id, "完成维修：" + result);
        notificationService.createBusinessNotification(
                ticket.getReporterId(), "REPAIR", "报修已完成",
                "您的报修工单 #" + id + " 已完成维修：" + result,
                BIZ_TICKET, id);
        return buildDetail(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RepairTicketVo close(Long id, RepairActionRequest request) {
        AuthUser admin = requireAdmin("仅管理员可以关闭报修");
        RepairTicket ticket = lockTicket(id);

        if (!STATUS_DONE.equals(ticket.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "只有已完成的工单可以关闭");
        }
        String remark = trimToNull(request == null ? null : request.getRemark());
        if (remark == null) {
            remark = "工单已关闭";
        }
        LocalDateTime now = systemMapper.selectNow();
        int rows = repairTicketMapper.close(id, now);
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "工单状态已变化，请刷新后重试");
        }
        insertProgress(id, admin.userId(), STATUS_CLOSED, remark, now);
        writeLog(admin.userId(), "REPAIR_CLOSE", id, "关闭工单：" + remark);
        return buildDetail(id);
    }

    // ------------------------------------------------------------------
    // 内部方法
    // ------------------------------------------------------------------

    private RepairTicket lockTicket(Long id) {
        RepairTicket ticket = repairTicketMapper.selectByIdForUpdate(id);
        if (ticket == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "报修工单不存在");
        }
        return ticket;
    }

    private RepairTicketVo buildDetail(Long id) {
        RepairTicketVo ticket = repairQueryMapper.selectTicketById(id);
        if (ticket == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "报修工单不存在");
        }
        decorate(List.of(ticket));
        ticket.setProgressList(loadProgress(id));
        return ticket;
    }

    private List<RepairProgressVo> loadProgress(Long ticketId) {
        List<RepairProgressVo> progressList = repairQueryMapper.selectProgress(ticketId);
        progressList.forEach(item -> item.setStatusText(
                STATUS_TEXTS.getOrDefault(item.getToStatus(), item.getToStatus())));
        return progressList;
    }

    private void insertProgress(Long ticketId, Long operatorId, String toStatus,
                                String remark, LocalDateTime now) {
        RepairProgress progress = new RepairProgress();
        progress.setTicketId(ticketId);
        progress.setOperatorId(operatorId);
        progress.setToStatus(toStatus);
        progress.setRemark(remark);
        progress.setCreatedAt(now);
        repairProgressMapper.insert(progress);
    }

    private void writeLog(Long operatorId, String action, Long ticketId, String detail) {
        OperationLog row = new OperationLog();
        row.setOperatorId(operatorId);
        row.setAction(action);
        row.setBizType(BIZ_TICKET);
        row.setBizId(ticketId);
        row.setDetail(detail != null && detail.length() > 500 ? detail.substring(0, 500) : detail);
        operationLogMapper.insert(row);
    }

    /**
     * 批量填充目标摘要，避免列表 N+1 查询。
     */
    private void decorate(List<RepairTicketVo> tickets) {
        if (tickets == null || tickets.isEmpty()) {
            return;
        }
        List<Long> roomIds = tickets.stream()
                .filter(t -> TARGET_ROOM.equals(t.getTargetType()))
                .map(RepairTicketVo::getTargetId).distinct().toList();
        List<Long> seatIds = tickets.stream()
                .filter(t -> TARGET_SEAT.equals(t.getTargetType()))
                .map(RepairTicketVo::getTargetId).distinct().toList();
        List<Long> equipmentIds = tickets.stream()
                .filter(t -> TARGET_EQUIPMENT.equals(t.getTargetType()))
                .map(RepairTicketVo::getTargetId).distinct().toList();

        Map<Long, RepairTargetVo> rooms = toMap(
                roomIds.isEmpty() ? List.of() : repairQueryMapper.selectRooms(roomIds));
        Map<Long, RepairTargetVo> seats = toMap(
                seatIds.isEmpty() ? List.of() : repairQueryMapper.selectSeats(seatIds));
        Map<Long, RepairTargetVo> equipments = toMap(
                equipmentIds.isEmpty() ? List.of() : repairQueryMapper.selectEquipments(equipmentIds));

        for (RepairTicketVo ticket : tickets) {
            ticket.setTargetTypeText(TARGET_TEXTS.getOrDefault(ticket.getTargetType(), ticket.getTargetType()));
            ticket.setStatusText(STATUS_TEXTS.getOrDefault(ticket.getStatus(), ticket.getStatus()));
            switch (ticket.getTargetType()) {
                case TARGET_ROOM -> {
                    RepairTargetVo target = rooms.get(ticket.getTargetId());
                    if (target != null) {
                        ticket.setBuildingName(target.getBuildingName());
                        ticket.setRoomName(target.getRoomName());
                        ticket.setTargetLabel(join(target.getBuildingName(), target.getRoomName()));
                    } else {
                        ticket.setTargetLabel("房间 #" + ticket.getTargetId());
                    }
                }
                case TARGET_SEAT -> {
                    RepairTargetVo target = seats.get(ticket.getTargetId());
                    if (target != null) {
                        ticket.setBuildingName(target.getBuildingName());
                        ticket.setRoomName(target.getRoomName());
                        ticket.setSeatLabel(target.getSeatLabel());
                        ticket.setTargetLabel(join(target.getBuildingName(), target.getRoomName(),
                                target.getSeatLabel()));
                    } else {
                        ticket.setTargetLabel("座位 #" + ticket.getTargetId());
                    }
                }
                case TARGET_EQUIPMENT -> {
                    RepairTargetVo target = equipments.get(ticket.getTargetId());
                    if (target != null) {
                        ticket.setEquipmentName(target.getEquipmentName());
                        String label = target.getEquipmentName();
                        if (ticket.getQuantity() != null) {
                            label = label + " ×" + ticket.getQuantity();
                        }
                        ticket.setTargetLabel(label);
                    } else {
                        ticket.setTargetLabel("设备 #" + ticket.getTargetId());
                    }
                }
                default -> ticket.setTargetLabel("未知对象");
            }
        }
    }

    private Map<Long, RepairTargetVo> toMap(List<RepairTargetVo> rows) {
        Map<Long, RepairTargetVo> map = new HashMap<>();
        rows.forEach(row -> map.put(row.getId(), row));
        return map;
    }

    private String join(String... parts) {
        StringBuilder builder = new StringBuilder();
        for (String part : parts) {
            if (part == null || part.isBlank()) {
                continue;
            }
            if (builder.length() > 0) {
                builder.append(" · ");
            }
            builder.append(part);
        }
        return builder.toString();
    }

    private RepairTargetVo loadTarget(String targetType, Long targetId) {
        List<RepairTargetVo> rows = switch (targetType) {
            case TARGET_ROOM -> repairQueryMapper.selectRooms(List.of(targetId));
            case TARGET_SEAT -> repairQueryMapper.selectSeats(List.of(targetId));
            case TARGET_EQUIPMENT -> repairQueryMapper.selectEquipments(List.of(targetId));
            default -> List.of();
        };
        if (rows.isEmpty()) {
            throw new BusinessException(ResultCode.NOT_FOUND, "报修对象不存在");
        }
        return rows.get(0);
    }

    private String normalizeStatus(String status) {
        String value = trimToNull(status);
        if (value == null) {
            return null;
        }
        String upper = value.toUpperCase();
        if (!STATUSES.contains(upper)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "状态筛选不合法");
        }
        return upper;
    }

    private String normalizeTargetType(String targetType) {
        String value = trimToNull(targetType);
        if (value == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请选择报修对象类型");
        }
        String upper = value.toUpperCase();
        if (!TARGET_TYPES.contains(upper)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "报修对象类型不合法");
        }
        return upper;
    }

    private String normalizeTargetTypeOrNull(String targetType) {
        return trimToNull(targetType) == null ? null : normalizeTargetType(targetType);
    }

    private String validateDate(String value, String label) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            return null;
        }
        try {
            LocalDate.parse(trimmed);
            return trimmed;
        } catch (DateTimeParseException ex) {
            throw new BusinessException(ResultCode.BAD_REQUEST, label + "格式应为 yyyy-MM-dd");
        }
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private boolean isAdmin(AuthUser user) {
        return "ADMIN".equals(user.roleCode());
    }

    private AuthUser requireLogin() {
        AuthUser authUser = LoginUserContext.get();
        if (authUser == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "未登录");
        }
        return authUser;
    }

    private AuthUser requireOwner(String message) {
        AuthUser authUser = requireLogin();
        if (!"STUDENT".equals(authUser.roleCode()) && !"TEACHER".equals(authUser.roleCode())) {
            throw new BusinessException(ResultCode.FORBIDDEN, message);
        }
        return authUser;
    }

    private AuthUser requireAdmin(String message) {
        AuthUser authUser = requireLogin();
        if (!isAdmin(authUser)) {
            throw new BusinessException(ResultCode.FORBIDDEN, message);
        }
        return authUser;
    }
}
