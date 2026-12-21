package com.campus.learning.space.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.learning.space.common.AuthUser;
import com.campus.learning.space.common.LoginUserContext;
import com.campus.learning.space.common.ResultCode;
import com.campus.learning.space.common.SeatTimeSlots;
import com.campus.learning.space.dto.CreateRoomReservationRequest;
import com.campus.learning.space.dto.RoomReservationReviewRequest;
import com.campus.learning.space.entity.Building;
import com.campus.learning.space.entity.OperationLog;
import com.campus.learning.space.entity.Room;
import com.campus.learning.space.entity.RoomOccupation;
import com.campus.learning.space.entity.RoomReservation;
import com.campus.learning.space.exception.BusinessException;
import com.campus.learning.space.mapper.BuildingMapper;
import com.campus.learning.space.mapper.OperationLogMapper;
import com.campus.learning.space.mapper.RoomMapper;
import com.campus.learning.space.mapper.RoomOccupationMapper;
import com.campus.learning.space.mapper.RoomReservationMapper;
import com.campus.learning.space.mapper.SystemMapper;
import com.campus.learning.space.service.NotificationService;
import com.campus.learning.space.service.RoomReservationService;
import com.campus.learning.space.service.SeatRuleService;
import com.campus.learning.space.vo.RoomOccupancyVo;
import com.campus.learning.space.vo.RoomReservationVo;
import com.campus.learning.space.vo.RoomVo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 教室预约实现。
 *
 * 并发与冲突控制分两层：
 * 1. 申请与审核前先查询 room_occupation，给出明确的业务提示；
 * 2. room_occupation.uk_room_slot 是最终防线，并发审核同一房间同一时段时，
 *    后插入的一方触发唯一约束，事务整单回滚并返回 409，申请保持 PENDING。
 *
 * 时间规则固定：30 分钟粒度、08:00–22:00、单次最长 4 小时、最多提前 7 天。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RoomReservationServiceImpl implements RoomReservationService {

    private static final String STATUS_PENDING = "PENDING";
    private static final String STATUS_APPROVED = "APPROVED";
    private static final String STATUS_REJECTED = "REJECTED";
    private static final String STATUS_CANCELLED = "CANCELLED";
    private static final String STATUS_FINISHED = "FINISHED";

    private static final Set<String> ALL_STATUSES = Set.of(
            STATUS_PENDING, STATUS_APPROVED, STATUS_REJECTED, STATUS_CANCELLED, STATUS_FINISHED);
    private static final Map<String, String> STATUS_TEXTS = Map.of(
            STATUS_PENDING, "待审核",
            STATUS_APPROVED, "已通过",
            STATUS_REJECTED, "已驳回",
            STATUS_CANCELLED, "已取消",
            STATUS_FINISHED, "已结束");

    private static final Set<String> ROOM_TYPES = Set.of("SEMINAR", "CLASSROOM");
    private static final String ROOM_OPEN = "OPEN";
    private static final String BUILDING_ENABLED = "ENABLED";
    private static final String SOURCE_TYPE_RESERVATION = "ROOM_RESERVATION";
    private static final String BIZ_TYPE = "ROOM_RESERVATION";

    private static final LocalTime OPEN_TIME = LocalTime.of(8, 0);
    private static final LocalTime CLOSE_TIME = LocalTime.of(22, 0);
    private static final int MAX_MINUTES = 240;
    private static final int ADVANCE_DAYS = 7;

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    private final RoomReservationMapper roomReservationMapper;
    private final RoomOccupationMapper roomOccupationMapper;
    private final RoomMapper roomMapper;
    private final BuildingMapper buildingMapper;
    private final OperationLogMapper operationLogMapper;
    private final SeatRuleService seatRuleService;
    private final SystemMapper systemMapper;
    private final NotificationService notificationService;

    @Override
    public List<RoomVo> availableRooms(LocalDate reserveDate, LocalTime startTime, LocalTime endTime,
                                       Integer peopleCount, Long buildingId, String roomType, String keyword) {
        AuthUser authUser = requireLogin();
        requireAnyRole(authUser, Set.of("TEACHER", "ADMIN"), "当前角色无权查询教室");

        if (roomType != null && !roomType.isBlank() && !ROOM_TYPES.contains(roomType)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "仅支持查询研讨室与教室");
        }
        if (peopleCount != null && peopleCount < 1) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "使用人数至少为 1");
        }

        boolean anyTimeParam = reserveDate != null || startTime != null || endTime != null;
        Integer startSlot = null;
        Integer endSlot = null;
        if (anyTimeParam) {
            if (reserveDate == null || startTime == null || endTime == null) {
                throw new BusinessException(ResultCode.BAD_REQUEST,
                        "指定时间段时必须同时提供日期、开始时间和结束时间");
            }
            List<Integer> slots = validateTime(reserveDate, startTime, endTime,
                    systemMapper.selectNow(), slotMinutes());
            startSlot = slots.get(0);
            endSlot = slots.get(slots.size() - 1) + 1;
        }

        String normalizedKeyword = keyword == null || keyword.isBlank() ? null : keyword.trim();
        return roomReservationMapper.selectAvailableRooms(reserveDate, startSlot, endSlot,
                peopleCount, buildingId, roomType, normalizedKeyword);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RoomReservationVo create(CreateRoomReservationRequest request) {
        AuthUser authUser = requireTeacher("仅教师可以提交教室预约");

        Room room = roomMapper.selectById(request.getRoomId());
        if (room == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "房间不存在");
        }
        Building building = buildingMapper.selectById(room.getBuildingId());
        if (building == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "楼栋不存在");
        }
        if (!ROOM_TYPES.contains(room.getRoomType())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "只能申请研讨室或教室");
        }
        if (!ROOM_OPEN.equals(room.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "该房间当前未开放");
        }
        if (!BUILDING_ENABLED.equals(building.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "该楼栋当前未开放");
        }
        if (request.getPeopleCount() > room.getCapacity()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "使用人数超过教室容量");
        }

        int slotMinutes = slotMinutes();
        LocalDateTime dbNow = systemMapper.selectNow();
        List<Integer> slots = validateTime(request.getReserveDate(), request.getStartTime(),
                request.getEndTime(), dbNow, slotMinutes);

        if (roomReservationMapper.countOccupationConflicts(room.getId(), request.getReserveDate(),
                slots.get(0), slots.get(slots.size() - 1) + 1) > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "该时段已被占用");
        }

        RoomReservation reservation = new RoomReservation();
        reservation.setApplicantId(authUser.userId());
        reservation.setRoomId(room.getId());
        reservation.setReserveDate(request.getReserveDate());
        reservation.setStartTime(request.getStartTime());
        reservation.setEndTime(request.getEndTime());
        reservation.setPeopleCount(request.getPeopleCount());
        reservation.setPurpose(request.getPurpose().trim());
        reservation.setStatus(STATUS_PENDING);
        roomReservationMapper.insert(reservation);

        writeLog(authUser.userId(), "ROOM_RESERVATION_APPLY", reservation.getId(),
                "提交教室预约：" + reservation.getPurpose());

        log.info("教室预约申请已提交: id={}, applicantId={}, roomId={}, date={}, {}~{}",
                reservation.getId(), authUser.userId(), room.getId(),
                reservation.getReserveDate(), reservation.getStartTime(), reservation.getEndTime());
        return fill(roomReservationMapper.selectVoByIdAndUser(reservation.getId(), authUser.userId()),
                dbNow);
    }

    @Override
    public List<RoomReservationVo> listMine(String status, LocalDate date) {
        AuthUser authUser = requireTeacher("当前角色无权查看教室预约");
        validateStatus(status);
        LocalDateTime dbNow = systemMapper.selectNow();
        return roomReservationMapper.selectMyReservations(authUser.userId(), status, date)
                .stream().map(vo -> fill(vo, dbNow)).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RoomReservationVo cancel(Long id) {
        AuthUser authUser = requireTeacher("当前角色无权取消教室预约");
        RoomReservation reservation = roomReservationMapper.selectByIdForUpdate(id);
        // 他人预约与不存在统一返回 404，避免探测
        if (reservation == null || !authUser.userId().equals(reservation.getApplicantId())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "预约不存在");
        }

        LocalDateTime dbNow = systemMapper.selectNow();
        if (STATUS_PENDING.equals(reservation.getStatus())) {
            int updated = roomReservationMapper.update(null,
                    Wrappers.<RoomReservation>lambdaUpdate()
                            .eq(RoomReservation::getId, id)
                            .eq(RoomReservation::getApplicantId, authUser.userId())
                            .eq(RoomReservation::getStatus, STATUS_PENDING)
                            .set(RoomReservation::getStatus, STATUS_CANCELLED));
            if (updated == 0) {
                throw new BusinessException(ResultCode.CONFLICT, "预约状态已变化，请刷新后重试");
            }
        } else if (STATUS_APPROVED.equals(reservation.getStatus())) {
            LocalDateTime startAt = LocalDateTime.of(reservation.getReserveDate(), reservation.getStartTime());
            if (!dbNow.isBefore(startAt)) {
                throw new BusinessException(ResultCode.CONFLICT, "预约已开始，不能取消");
            }
            int updated = roomReservationMapper.update(null,
                    Wrappers.<RoomReservation>lambdaUpdate()
                            .eq(RoomReservation::getId, id)
                            .eq(RoomReservation::getApplicantId, authUser.userId())
                            .eq(RoomReservation::getStatus, STATUS_APPROVED)
                            .set(RoomReservation::getStatus, STATUS_CANCELLED));
            if (updated == 0) {
                throw new BusinessException(ResultCode.CONFLICT, "预约状态已变化，请刷新后重试");
            }
            // 只释放本预约自己的占用
            roomOccupationMapper.delete(Wrappers.<RoomOccupation>lambdaQuery()
                    .eq(RoomOccupation::getSourceType, SOURCE_TYPE_RESERVATION)
                    .eq(RoomOccupation::getSourceId, id));
        } else {
            throw new BusinessException(ResultCode.CONFLICT, "当前状态不能取消");
        }

        writeLog(authUser.userId(), "ROOM_RESERVATION_CANCEL", id, "教师取消预约");
        log.info("教室预约已取消: id={}, applicantId={}, previousStatus={}",
                id, authUser.userId(), reservation.getStatus());
        return fill(roomReservationMapper.selectVoByIdAndUser(id, authUser.userId()), dbNow);
    }

    @Override
    public List<RoomReservationVo> adminList(String status, LocalDate date, Long roomId) {
        requireAdmin("仅管理员可以查看教室预约");
        validateStatus(status);
        LocalDateTime dbNow = systemMapper.selectNow();
        return roomReservationMapper.selectAdminReservations(status, date, roomId)
                .stream().map(vo -> fill(vo, dbNow)).toList();
    }

    @Override
    public RoomReservationVo adminDetail(Long id) {
        requireAdmin("仅管理员可以查看教室预约");
        RoomReservationVo vo = roomReservationMapper.selectReservationDetail(id);
        if (vo == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "预约不存在");
        }
        return fill(vo, systemMapper.selectNow());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RoomReservationVo review(Long id, RoomReservationReviewRequest request) {
        AuthUser admin = requireAdmin("仅管理员可以审核教室预约");
        RoomReservation reservation = roomReservationMapper.selectByIdForUpdate(id);
        if (reservation == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "预约不存在");
        }
        if (!STATUS_PENDING.equals(reservation.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "该申请已处理，请刷新");
        }

        LocalDateTime dbNow = systemMapper.selectNow();
        if (Boolean.TRUE.equals(request.getApproved())) {
            approve(reservation, admin, dbNow);
        } else {
            String reason = request.getRejectReason() == null ? "" : request.getRejectReason().trim();
            if (reason.isEmpty()) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "驳回时必须填写驳回原因");
            }
            int updated = roomReservationMapper.update(null,
                    Wrappers.<RoomReservation>lambdaUpdate()
                            .eq(RoomReservation::getId, id)
                            .eq(RoomReservation::getStatus, STATUS_PENDING)
                            .set(RoomReservation::getStatus, STATUS_REJECTED)
                            .set(RoomReservation::getReviewerId, admin.userId())
                            .set(RoomReservation::getReviewTime, dbNow)
                            .set(RoomReservation::getRejectReason, reason));
            if (updated == 0) {
                throw new BusinessException(ResultCode.CONFLICT, "该申请已处理，请刷新");
            }
            writeLog(admin.userId(), "ROOM_RESERVATION_REJECT", id, "驳回：" + reason);
            notificationService.createBusinessNotification(
                    reservation.getApplicantId(), "AUDIT", "教室预约已驳回",
                    "您申请的教室 " + reservation.getReserveDate() + " "
                            + reservation.getStartTime().format(HH_MM) + "-"
                            + reservation.getEndTime().format(HH_MM) + " 被驳回：" + reason,
                    BIZ_TYPE, id);
            log.info("教室预约已驳回: id={}, reviewerId={}", id, admin.userId());
        }

        return fill(roomReservationMapper.selectReservationDetail(id), dbNow);
    }

    @Override
    public RoomOccupancyVo occupancy(LocalDate date, Long buildingId, Long roomId) {
        requireAdmin("仅管理员可以查看教室占用");
        if (date == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "日期不能为空");
        }

        int slotMinutes = slotMinutes();
        int openSlot = SeatTimeSlots.toSlot(OPEN_TIME, slotMinutes);
        int closeSlot = SeatTimeSlots.toSlot(CLOSE_TIME, slotMinutes);

        List<RoomVo> rooms = roomReservationMapper.selectOccupancyRooms(buildingId, roomId);
        List<RoomOccupancyVo.OccupiedSlotRow> rows = roomReservationMapper.selectOccupiedSlots(
                date, openSlot, closeSlot, buildingId, roomId);
        Map<Long, List<RoomOccupancyVo.OccupiedSlotRow>> byRoom = rows.stream()
                .collect(Collectors.groupingBy(RoomOccupancyVo.OccupiedSlotRow::getRoomId,
                        LinkedHashMap::new, Collectors.toList()));

        RoomOccupancyVo vo = new RoomOccupancyVo();
        vo.setDate(date);
        vo.setSlotMinutes(slotMinutes);
        vo.setOpenSlot(openSlot);
        vo.setCloseSlot(closeSlot);
        vo.setOpenTime(OPEN_TIME.format(HH_MM));
        vo.setCloseTime(CLOSE_TIME.format(HH_MM));

        List<RoomOccupancyVo.RoomItem> items = new ArrayList<>(rooms.size());
        for (RoomVo room : rooms) {
            RoomOccupancyVo.RoomItem item = new RoomOccupancyVo.RoomItem();
            item.setRoom(room);
            List<RoomOccupancyVo.OccupiedSlotRow> roomRows =
                    byRoom.getOrDefault(room.getId(), List.of());
            List<RoomOccupancyVo.SlotItem> slotItems = new ArrayList<>(roomRows.size());
            for (RoomOccupancyVo.OccupiedSlotRow row : roomRows) {
                LocalTime slotStart = LocalTime.MIN.plusMinutes((long) row.getSlotIndex() * slotMinutes);
                RoomOccupancyVo.SlotItem slot = new RoomOccupancyVo.SlotItem();
                slot.setSlotIndex(row.getSlotIndex());
                slot.setStartTime(slotStart.format(HH_MM));
                slot.setEndTime(slotStart.plusMinutes(slotMinutes).format(HH_MM));
                slot.setSourceType(row.getSourceType());
                slot.setSourceLabel(row.getSourceLabel());
                slotItems.add(slot);
            }
            item.setSlots(slotItems);
            items.add(item);
        }
        vo.setRooms(items);
        return vo;
    }

    /**
     * 审核通过：锁定行后再次检查教室状态、容量与时段冲突，
     * 条件更新成功后才写入占用；唯一约束冲突时整单回滚。
     */
    private void approve(RoomReservation reservation, AuthUser admin, LocalDateTime dbNow) {
        LocalDateTime startAt = LocalDateTime.of(reservation.getReserveDate(), reservation.getStartTime());
        if (!startAt.isAfter(dbNow)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "预约开始时间已过");
        }

        Room room = roomMapper.selectById(reservation.getRoomId());
        if (room == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "房间不存在");
        }
        Building building = buildingMapper.selectById(room.getBuildingId());
        if (building == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "楼栋不存在");
        }
        if (!ROOM_OPEN.equals(room.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "该房间当前未开放");
        }
        if (!BUILDING_ENABLED.equals(building.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "该楼栋当前未开放");
        }
        if (!ROOM_TYPES.contains(room.getRoomType())) {
            throw new BusinessException(ResultCode.CONFLICT, "该房间当前不支持教室预约");
        }
        if (reservation.getPeopleCount() > room.getCapacity()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "使用人数超过教室容量");
        }

        int slotMinutes = slotMinutes();
        List<Integer> slots = SeatTimeSlots.rangeSlots(reservation.getStartTime(),
                reservation.getEndTime(), slotMinutes);
        if (roomReservationMapper.countOccupationConflicts(room.getId(), reservation.getReserveDate(),
                slots.get(0), slots.get(slots.size() - 1) + 1) > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "该时段已被占用");
        }

        int updated = roomReservationMapper.update(null,
                Wrappers.<RoomReservation>lambdaUpdate()
                        .eq(RoomReservation::getId, reservation.getId())
                        .eq(RoomReservation::getStatus, STATUS_PENDING)
                        .set(RoomReservation::getStatus, STATUS_APPROVED)
                        .set(RoomReservation::getReviewerId, admin.userId())
                        .set(RoomReservation::getReviewTime, dbNow));
        if (updated == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "该申请已处理，请刷新");
        }

        try {
            for (Integer slotIndex : slots) {
                RoomOccupation occupation = new RoomOccupation();
                occupation.setRoomId(room.getId());
                occupation.setOccupyDate(reservation.getReserveDate());
                occupation.setSlotIndex(slotIndex);
                occupation.setSourceType(SOURCE_TYPE_RESERVATION);
                occupation.setSourceId(reservation.getId());
                roomOccupationMapper.insert(occupation);
            }
        } catch (DuplicateKeyException ex) {
            // 并发审核同一时段：唯一约束兜底，事务回滚，申请仍为 PENDING
            log.info("教室预约审核冲突: reservationId={}, roomId={}, date={}, slots={}",
                    reservation.getId(), room.getId(), reservation.getReserveDate(), slots);
            throw new BusinessException(ResultCode.CONFLICT, "该时段已被占用");
        }

        writeLog(admin.userId(), "ROOM_RESERVATION_APPROVE", reservation.getId(), "审核通过");
        notificationService.createBusinessNotification(
                reservation.getApplicantId(), "AUDIT", "教室预约审核通过",
                "您申请的教室 " + reservation.getReserveDate() + " "
                        + reservation.getStartTime().format(HH_MM) + "-"
                        + reservation.getEndTime().format(HH_MM) + " 已通过审核，请按时到场。",
                BIZ_TYPE, reservation.getId());
        log.info("教室预约审核通过: id={}, reviewerId={}, roomId={}, slots={}",
                reservation.getId(), admin.userId(), room.getId(), slots.size());
    }

    /**
     * 校验日期、时间窗口、对齐、时长与提前天数，返回覆盖的时间槽。
     */
    private List<Integer> validateTime(LocalDate date, LocalTime start, LocalTime end,
                                       LocalDateTime dbNow, int slotMinutes) {
        LocalDate today = dbNow.toLocalDate();
        if (date.isBefore(today)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "预约日期不能早于今天");
        }
        if (date.isAfter(today.plusDays(ADVANCE_DAYS))) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "最多只能提前 " + ADVANCE_DAYS + " 天预约");
        }

        int startSlot = SeatTimeSlots.toSlot(start, slotMinutes);
        int endSlot = SeatTimeSlots.toSlot(end, slotMinutes);
        int openSlot = SeatTimeSlots.toSlot(OPEN_TIME, slotMinutes);
        int closeSlot = SeatTimeSlots.toSlot(CLOSE_TIME, slotMinutes);
        if (startSlot < openSlot || endSlot > closeSlot) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "预约时间必须在 08:00–22:00 之间");
        }
        if (endSlot <= startSlot) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "结束时间必须晚于开始时间");
        }
        if ((endSlot - startSlot) * slotMinutes > MAX_MINUTES) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "单次预约不能超过 4 小时");
        }
        if (date.equals(today) && !LocalDateTime.of(date, start).isAfter(dbNow)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "预约开始时间已过");
        }

        List<Integer> slots = new ArrayList<>(endSlot - startSlot);
        for (int i = startSlot; i < endSlot; i++) {
            slots.add(i);
        }
        return slots;
    }

    private int slotMinutes() {
        return seatRuleService.current().getSlotMinutes();
    }

    private void validateStatus(String status) {
        if (status != null && !status.isBlank() && !ALL_STATUSES.contains(status)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "不支持的预约状态: " + status);
        }
    }

    private RoomReservationVo fill(RoomReservationVo vo, LocalDateTime dbNow) {
        if (vo == null) {
            return null;
        }
        vo.setStatusText(STATUS_TEXTS.getOrDefault(vo.getStatus(), vo.getStatus()));
        vo.setCanCancel(canCancel(vo, dbNow));
        return vo;
    }

    private boolean canCancel(RoomReservationVo vo, LocalDateTime dbNow) {
        if (STATUS_PENDING.equals(vo.getStatus())) {
            return true;
        }
        if (STATUS_APPROVED.equals(vo.getStatus())) {
            return LocalDateTime.of(vo.getReserveDate(), vo.getStartTime()).isAfter(dbNow);
        }
        return false;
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

    private AuthUser requireTeacher(String message) {
        AuthUser authUser = requireLogin();
        requireAnyRole(authUser, Set.of("TEACHER"), message);
        return authUser;
    }

    private AuthUser requireAdmin(String message) {
        AuthUser authUser = requireLogin();
        requireAnyRole(authUser, Set.of("ADMIN"), message);
        return authUser;
    }

    private void requireAnyRole(AuthUser authUser, Set<String> roles, String message) {
        if (!roles.contains(authUser.roleCode())) {
            throw new BusinessException(ResultCode.FORBIDDEN, message);
        }
    }
}
