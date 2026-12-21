package com.campus.learning.space.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.learning.space.common.AuthUser;
import com.campus.learning.space.common.LoginUserContext;
import com.campus.learning.space.common.ResultCode;
import com.campus.learning.space.common.SeatTimeSlots;
import com.campus.learning.space.dto.SeatReserveRequest;
import com.campus.learning.space.entity.Building;
import com.campus.learning.space.entity.Room;
import com.campus.learning.space.entity.Seat;
import com.campus.learning.space.entity.SeatOccupation;
import com.campus.learning.space.entity.SeatReservation;
import com.campus.learning.space.entity.SeatReservationLog;
import com.campus.learning.space.entity.SeatUserSlot;
import com.campus.learning.space.exception.BusinessException;
import com.campus.learning.space.mapper.BuildingMapper;
import com.campus.learning.space.mapper.RoomMapper;
import com.campus.learning.space.mapper.SeatMapper;
import com.campus.learning.space.mapper.SeatOccupationMapper;
import com.campus.learning.space.mapper.SeatReservationLogMapper;
import com.campus.learning.space.mapper.SeatReservationMapper;
import com.campus.learning.space.mapper.SeatUserSlotMapper;
import com.campus.learning.space.mapper.SystemMapper;
import com.campus.learning.space.service.SeatReservationService;
import com.campus.learning.space.service.SeatRuleService;
import com.campus.learning.space.vo.SeatReservationVo;
import com.campus.learning.space.vo.SeatRuleVo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 座位预约实现。
 *
 * 并发控制分两层：
 * 1. 插入前先查询冲突，用于给出明确的业务提示；
 * 2. seat_occupation.uk_seat_slot 与 seat_user_slot.uk_user_slot 是最终防线，
 *    两个请求同时通过查询时，后插入的一方必然触发唯一约束，事务整单回滚。
 * 取消使用 lock_version 条件更新，防止并发状态覆盖。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SeatReservationServiceImpl implements SeatReservationService {

    private static final String STATUS_WAIT_CHECKIN = "WAIT_CHECKIN";
    private static final String STATUS_IN_USE = "IN_USE";
    private static final String STATUS_TEMP_LEAVE = "TEMP_LEAVE";
    private static final String STATUS_FINISHED = "FINISHED";
    private static final String STATUS_CANCELLED = "CANCELLED";
    private static final String STATUS_RELEASED = "RELEASED";

    /** 计入每日次数的状态：已取消和已释放不再占用次数 */
    private static final List<String> ACTIVE_STATUSES = List.of(STATUS_WAIT_CHECKIN, STATUS_IN_USE, STATUS_TEMP_LEAVE);
    private static final Set<String> ALL_STATUSES = Set.of(
            STATUS_WAIT_CHECKIN, STATUS_IN_USE, STATUS_TEMP_LEAVE,
            STATUS_FINISHED, STATUS_CANCELLED, STATUS_RELEASED);
    private static final Map<String, String> STATUS_TEXTS = Map.of(
            STATUS_WAIT_CHECKIN, "待签到",
            STATUS_IN_USE, "使用中",
            STATUS_TEMP_LEAVE, "暂离中",
            STATUS_FINISHED, "已完成",
            STATUS_CANCELLED, "已取消",
            STATUS_RELEASED, "已释放");

    /** 允许预约自习座位的角色：学生与教师（seed 数据中两者都有 seat:reserve 权限） */
    private static final Set<String> RESERVE_ROLES = Set.of("STUDENT", "TEACHER");

    private static final String RESOURCE_OPEN = "OPEN";
    private static final String BUILDING_ENABLED = "ENABLED";
    private static final String SEAT_OPEN = "OPEN";

    private final SeatReservationMapper seatReservationMapper;
    private final SeatOccupationMapper seatOccupationMapper;
    private final SeatUserSlotMapper seatUserSlotMapper;
    private final SeatReservationLogMapper seatReservationLogMapper;
    private final SeatMapper seatMapper;
    private final RoomMapper roomMapper;
    private final BuildingMapper buildingMapper;
    private final SeatRuleService seatRuleService;
    private final SystemMapper systemMapper;

    @Override
    public SeatRuleVo rules() {
        return seatRuleService.current();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SeatReservationVo create(SeatReserveRequest request) {
        AuthUser authUser = requireLogin();
        requireReserveRole(authUser.roleCode());

        SeatRuleVo rules = seatRuleService.current();
        Seat seat = seatMapper.selectById(request.getSeatId());
        if (seat == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "座位不存在");
        }
        Room room = roomMapper.selectById(seat.getRoomId());
        if (room == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "座位所属房间不存在");
        }
        Building building = buildingMapper.selectById(room.getBuildingId());
        if (building == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "座位所属楼栋不存在");
        }

        if (!SEAT_OPEN.equals(seat.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "该座位当前未开放，不能预约");
        }
        if (!RESOURCE_OPEN.equals(room.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "该房间当前未开放，不能预约");
        }
        if (!BUILDING_ENABLED.equals(building.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "该楼栋当前未开放，不能预约");
        }

        LocalDate reserveDate = request.getReserveDate();
        LocalDate today = LocalDate.now();
        if (reserveDate.isBefore(today)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "预约日期不能早于今天");
        }
        if (reserveDate.isAfter(today.plusDays(rules.getAdvanceDays()))) {
            throw new BusinessException(ResultCode.BAD_REQUEST,
                    "最多只能提前 " + rules.getAdvanceDays() + " 天预约");
        }

        LocalTime startTime = request.getStartTime();
        LocalTime endTime = request.getEndTime();
        int startMinutes = startTime.getHour() * 60 + startTime.getMinute();
        int endMinutes = endTime.getHour() * 60 + endTime.getMinute();
        if (endMinutes <= startMinutes) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "结束时间必须晚于开始时间");
        }
        if (endMinutes - startMinutes > rules.getMaxMinutes()) {
            throw new BusinessException(ResultCode.BAD_REQUEST,
                    "单次预约不能超过 " + rules.getMaxMinutes() + " 分钟");
        }
        List<Integer> slots = SeatTimeSlots.rangeSlots(startTime, endTime, rules.getSlotMinutes());

        if (reserveDate.equals(today) && !startTime.isAfter(LocalTime.now())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "开始时间必须晚于当前时间");
        }

        Long activeCount = seatReservationMapper.selectCount(
                Wrappers.<SeatReservation>lambdaQuery()
                        .eq(SeatReservation::getUserId, authUser.userId())
                        .eq(SeatReservation::getReserveDate, reserveDate)
                        .in(SeatReservation::getStatus, ACTIVE_STATUSES));
        if (activeCount != null && activeCount >= rules.getDailyLimit()) {
            throw new BusinessException(ResultCode.CONFLICT,
                    "同一日期最多预约 " + rules.getDailyLimit() + " 次");
        }

        // 先查冲突，给出明确提示；并发时仍由唯一约束兜底
        Long seatConflict = seatOccupationMapper.selectCount(
                Wrappers.<SeatOccupation>lambdaQuery()
                        .eq(SeatOccupation::getSeatId, seat.getId())
                        .eq(SeatOccupation::getOccupyDate, reserveDate)
                        .in(SeatOccupation::getSlotIndex, slots));
        if (seatConflict != null && seatConflict > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "该座位在所选时段已被预约，请重新选择");
        }
        Long userConflict = seatUserSlotMapper.selectCount(
                Wrappers.<SeatUserSlot>lambdaQuery()
                        .eq(SeatUserSlot::getUserId, authUser.userId())
                        .eq(SeatUserSlot::getOccupyDate, reserveDate)
                        .in(SeatUserSlot::getSlotIndex, slots));
        if (userConflict != null && userConflict > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "你在所选时段已有其他座位预约");
        }

        SeatReservation reservation = new SeatReservation();
        reservation.setUserId(authUser.userId());
        reservation.setSeatId(seat.getId());
        reservation.setReserveDate(reserveDate);
        reservation.setStartTime(startTime);
        reservation.setEndTime(endTime);
        reservation.setStatus(STATUS_WAIT_CHECKIN);
        reservation.setCheckinDeadline(LocalDateTime.of(reserveDate, startTime)
                .plusMinutes(rules.getCheckinMinutes()));
        reservation.setLockVersion(0);
        seatReservationMapper.insert(reservation);

        try {
            for (Integer slot : slots) {
                SeatOccupation occupation = new SeatOccupation();
                occupation.setSeatId(seat.getId());
                occupation.setOccupyDate(reserveDate);
                occupation.setSlotIndex(slot);
                occupation.setReservationId(reservation.getId());
                seatOccupationMapper.insert(occupation);

                SeatUserSlot userSlot = new SeatUserSlot();
                userSlot.setUserId(authUser.userId());
                userSlot.setOccupyDate(reserveDate);
                userSlot.setSlotIndex(slot);
                userSlot.setReservationId(reservation.getId());
                seatUserSlotMapper.insert(userSlot);
            }
        } catch (DuplicateKeyException ex) {
            // 并发竞争：唯一约束拒绝重复占用，整个事务回滚
            String message = String.valueOf(ex.getMessage());
            if (message.contains("uk_user_slot")) {
                throw new BusinessException(ResultCode.CONFLICT, "你在所选时段已有其他座位预约");
            }
            throw new BusinessException(ResultCode.CONFLICT, "该座位在所选时段已被其他用户预约，请重新选择");
        }

        SeatReservationLog createLog = new SeatReservationLog();
        createLog.setReservationId(reservation.getId());
        createLog.setAction("CREATE");
        createLog.setOperatorId(authUser.userId());
        createLog.setRemark("创建座位预约");
        seatReservationLogMapper.insert(createLog);

        log.info("座位预约成功: reservationId={}, userId={}, seatId={}, date={}, {}~{}",
                reservation.getId(), authUser.userId(), seat.getId(), reserveDate, startTime, endTime);
        return fillStatusText(seatReservationMapper.selectVoByIdAndUser(reservation.getId(), authUser.userId()));
    }

    @Override
    public List<SeatReservationVo> listMine(LocalDate date, String status) {
        AuthUser authUser = requireLogin();
        if (status != null && !status.isBlank() && !ALL_STATUSES.contains(status)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "不支持的预约状态: " + status);
        }
        return seatReservationMapper.selectVoByUser(authUser.userId(), date, status)
                .stream().map(this::fillStatusText).toList();
    }

    @Override
    public SeatReservationVo detail(Long id) {
        AuthUser authUser = requireLogin();
        SeatReservationVo vo = seatReservationMapper.selectVoByIdAndUser(id, authUser.userId());
        if (vo == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "预约不存在");
        }
        return fillStatusText(vo);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SeatReservationVo cancel(Long id) {
        AuthUser authUser = requireLogin();
        requireReserveRole(authUser.roleCode());

        SeatReservation reservation = seatReservationMapper.selectById(id);
        if (reservation == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "预约不存在");
        }
        if (!authUser.userId().equals(reservation.getUserId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "不能取消他人的预约");
        }
        if (!STATUS_WAIT_CHECKIN.equals(reservation.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "当前预约状态不允许取消");
        }
        if (LocalDateTime.now().isAfter(reservation.getCheckinDeadline())) {
            throw new BusinessException(ResultCode.CONFLICT, "已超过签到期限，无法取消");
        }

        // 条件更新：状态 + 乐观锁版本必须同时匹配，防止并发重复取消
        int updated = seatReservationMapper.update(null,
                Wrappers.<SeatReservation>lambdaUpdate()
                        .eq(SeatReservation::getId, id)
                        .eq(SeatReservation::getUserId, authUser.userId())
                        .eq(SeatReservation::getStatus, STATUS_WAIT_CHECKIN)
                        .eq(SeatReservation::getLockVersion, reservation.getLockVersion())
                        .set(SeatReservation::getStatus, STATUS_CANCELLED)
                        .setSql("lock_version = lock_version + 1"));
        if (updated == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "预约状态已变化，请刷新后重试");
        }

        seatOccupationMapper.delete(
                Wrappers.<SeatOccupation>lambdaQuery().eq(SeatOccupation::getReservationId, id));
        seatUserSlotMapper.delete(
                Wrappers.<SeatUserSlot>lambdaQuery().eq(SeatUserSlot::getReservationId, id));

        SeatReservationLog cancelLog = new SeatReservationLog();
        cancelLog.setReservationId(id);
        cancelLog.setAction("CANCEL");
        cancelLog.setOperatorId(authUser.userId());
        cancelLog.setRemark("用户取消预约");
        seatReservationLogMapper.insert(cancelLog);

        log.info("座位预约已取消: reservationId={}, userId={}", id, authUser.userId());
        return fillStatusText(seatReservationMapper.selectVoByIdAndUser(id, authUser.userId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SeatReservationVo checkIn(Long id) {
        AuthUser authUser = requireLogin();
        SeatReservation reservation = requireOwnReservation(id, authUser);
        if (!STATUS_WAIT_CHECKIN.equals(reservation.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "当前预约状态不允许签到");
        }

        LocalDateTime dbNow = systemMapper.selectNow();
        LocalDateTime startAt = LocalDateTime.of(reservation.getReserveDate(), reservation.getStartTime());
        if (dbNow.isBefore(startAt)) {
            throw new BusinessException(ResultCode.CONFLICT, "还未到预约开始时间，不能签到");
        }
        if (dbNow.isAfter(reservation.getCheckinDeadline())) {
            throw new BusinessException(ResultCode.CONFLICT, "已超过签到期限，不能签到");
        }

        int updated = seatReservationMapper.update(null,
                Wrappers.<SeatReservation>lambdaUpdate()
                        .eq(SeatReservation::getId, id)
                        .eq(SeatReservation::getUserId, authUser.userId())
                        .eq(SeatReservation::getStatus, STATUS_WAIT_CHECKIN)
                        .eq(SeatReservation::getLockVersion, reservation.getLockVersion())
                        .ge(SeatReservation::getCheckinDeadline, dbNow)
                        .set(SeatReservation::getStatus, STATUS_IN_USE)
                        .set(SeatReservation::getCheckinTime, dbNow)
                        .setSql("lock_version = lock_version + 1"));
        if (updated == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "预约状态已变化，请刷新后重试");
        }

        writeLog(id, "CHECKIN", authUser.userId(), "到场签到");
        log.info("座位签到成功: reservationId={}, userId={}, checkinTime={}", id, authUser.userId(), dbNow);
        return fillStatusText(seatReservationMapper.selectVoByIdAndUser(id, authUser.userId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SeatReservationVo leave(Long id) {
        AuthUser authUser = requireLogin();
        SeatReservation reservation = requireOwnReservation(id, authUser);
        if (!STATUS_IN_USE.equals(reservation.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "当前预约状态不允许暂离");
        }

        LocalDateTime dbNow = systemMapper.selectNow();
        Integer leaveMinutes = seatRuleService.tempLeaveMinutesOrNull();
        LocalDateTime leaveDeadline = leaveMinutes == null ? null : dbNow.plusMinutes(leaveMinutes);

        int updated = seatReservationMapper.update(null,
                Wrappers.<SeatReservation>lambdaUpdate()
                        .eq(SeatReservation::getId, id)
                        .eq(SeatReservation::getUserId, authUser.userId())
                        .eq(SeatReservation::getStatus, STATUS_IN_USE)
                        .eq(SeatReservation::getLockVersion, reservation.getLockVersion())
                        .set(SeatReservation::getStatus, STATUS_TEMP_LEAVE)
                        .set(SeatReservation::getLeaveStart, dbNow)
                        .set(SeatReservation::getLeaveDeadline, leaveDeadline)
                        .setSql("lock_version = lock_version + 1"));
        if (updated == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "预约状态已变化，请刷新后重试");
        }

        String remark = leaveMinutes == null
                ? "暂离（sys_config.temp_leave_minutes 未配置，不设暂离期限）"
                : "暂离，" + leaveMinutes + " 分钟内需返回";
        writeLog(id, "TEMP_LEAVE", authUser.userId(), remark);
        log.info("座位暂离成功: reservationId={}, userId={}, leaveDeadline={}", id, authUser.userId(), leaveDeadline);
        return fillStatusText(seatReservationMapper.selectVoByIdAndUser(id, authUser.userId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SeatReservationVo returnSeat(Long id) {
        AuthUser authUser = requireLogin();
        SeatReservation reservation = requireOwnReservation(id, authUser);
        if (!STATUS_TEMP_LEAVE.equals(reservation.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "当前预约状态不允许返回");
        }

        LocalDateTime dbNow = systemMapper.selectNow();
        if (reservation.getLeaveDeadline() != null && dbNow.isAfter(reservation.getLeaveDeadline())) {
            throw new BusinessException(ResultCode.CONFLICT, "已超过暂离期限，无法返回");
        }

        int updated = seatReservationMapper.update(null,
                Wrappers.<SeatReservation>lambdaUpdate()
                        .eq(SeatReservation::getId, id)
                        .eq(SeatReservation::getUserId, authUser.userId())
                        .eq(SeatReservation::getStatus, STATUS_TEMP_LEAVE)
                        .eq(SeatReservation::getLockVersion, reservation.getLockVersion())
                        .and(w -> w.isNull(SeatReservation::getLeaveDeadline)
                                .or()
                                .ge(SeatReservation::getLeaveDeadline, dbNow))
                        .set(SeatReservation::getStatus, STATUS_IN_USE)
                        .set(SeatReservation::getLeaveStart, null)
                        .set(SeatReservation::getLeaveDeadline, null)
                        .setSql("lock_version = lock_version + 1"));
        if (updated == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "预约状态已变化，请刷新后重试");
        }

        writeLog(id, "RETURN", authUser.userId(), "返回座位");
        log.info("座位返回成功: reservationId={}, userId={}", id, authUser.userId());
        return fillStatusText(seatReservationMapper.selectVoByIdAndUser(id, authUser.userId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SeatReservationVo finish(Long id) {
        AuthUser authUser = requireLogin();
        SeatReservation reservation = requireOwnReservation(id, authUser);
        if (!STATUS_IN_USE.equals(reservation.getStatus())
                && !STATUS_TEMP_LEAVE.equals(reservation.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "当前预约状态不允许提前结束");
        }

        LocalDateTime dbNow = systemMapper.selectNow();
        // 暂离已超期时优先拒绝，必须交由暂离超时任务释放并记录信用事件
        if (STATUS_TEMP_LEAVE.equals(reservation.getStatus())
                && reservation.getLeaveDeadline() != null
                && dbNow.isAfter(reservation.getLeaveDeadline())) {
            throw new BusinessException(ResultCode.CONFLICT, "已超过暂离期限，无法提前结束");
        }

        LocalDateTime plannedEnd = LocalDateTime.of(reservation.getReserveDate(), reservation.getEndTime());
        boolean expired = !dbNow.isBefore(plannedEnd);
        LocalDateTime actualEndTime = expired ? plannedEnd : dbNow;

        int updated = seatReservationMapper.update(null,
                Wrappers.<SeatReservation>lambdaUpdate()
                        .eq(SeatReservation::getId, id)
                        .eq(SeatReservation::getUserId, authUser.userId())
                        .in(SeatReservation::getStatus, List.of(STATUS_IN_USE, STATUS_TEMP_LEAVE))
                        .eq(SeatReservation::getLockVersion, reservation.getLockVersion())
                        .set(SeatReservation::getStatus, STATUS_FINISHED)
                        .set(SeatReservation::getActualEndTime, actualEndTime)
                        .setSql("lock_version = lock_version + 1"));
        if (updated == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "预约状态已变化，请刷新后重试");
        }

        int released;
        if (expired) {
            // 已到计划结束时间：按正常完成处理，释放该预约全部占用
            released = releaseAllOccupations(id);
        } else {
            // 只释放“槽开始时间 >= 实际结束时间”的占用，正在使用的当前槽保留。
            // 用秒级计算，避免 actual_end_time 落在槽边界后几秒时误删刚进入使用的当前槽。
            int slotMinutes = seatRuleService.current().getSlotMinutes();
            int nowSeconds = dbNow.getHour() * 3600 + dbNow.getMinute() * 60 + dbNow.getSecond();
            int slotSeconds = slotMinutes * 60;
            int releaseFromSlot = (nowSeconds + slotSeconds - 1) / slotSeconds;
            released = releaseOccupationsFromSlot(id, releaseFromSlot);
        }

        String remark = expired
                ? "已到计划结束时间，按正常完成处理，释放占用 " + released + " 条"
                : "用户提前结束，释放占用 " + released + " 条";
        writeLog(id, "FINISH", authUser.userId(), remark);
        log.info("座位预约已结束: reservationId={}, userId={}, expired={}, released={}", id, authUser.userId(), expired, released);
        return fillStatusText(seatReservationMapper.selectVoByIdAndUser(id, authUser.userId()));
    }

    private SeatReservation requireOwnReservation(Long id, AuthUser authUser) {
        SeatReservation reservation = seatReservationMapper.selectById(id);
        if (reservation == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "预约不存在");
        }
        if (!authUser.userId().equals(reservation.getUserId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "不能操作他人的预约");
        }
        return reservation;
    }

    private int releaseAllOccupations(Long reservationId) {
        int occupations = seatOccupationMapper.delete(
                Wrappers.<SeatOccupation>lambdaQuery().eq(SeatOccupation::getReservationId, reservationId));
        int userSlots = seatUserSlotMapper.delete(
                Wrappers.<SeatUserSlot>lambdaQuery().eq(SeatUserSlot::getReservationId, reservationId));
        return occupations + userSlots;
    }

    private int releaseOccupationsFromSlot(Long reservationId, int fromSlot) {
        int occupations = seatOccupationMapper.delete(
                Wrappers.<SeatOccupation>lambdaQuery()
                        .eq(SeatOccupation::getReservationId, reservationId)
                        .ge(SeatOccupation::getSlotIndex, fromSlot));
        int userSlots = seatUserSlotMapper.delete(
                Wrappers.<SeatUserSlot>lambdaQuery()
                        .eq(SeatUserSlot::getReservationId, reservationId)
                        .ge(SeatUserSlot::getSlotIndex, fromSlot));
        return occupations + userSlots;
    }

    private void writeLog(Long reservationId, String action, Long operatorId, String remark) {
        SeatReservationLog logRow = new SeatReservationLog();
        logRow.setReservationId(reservationId);
        logRow.setAction(action);
        logRow.setOperatorId(operatorId);
        logRow.setRemark(remark);
        seatReservationLogMapper.insert(logRow);
    }

    private AuthUser requireLogin() {
        AuthUser authUser = LoginUserContext.get();
        if (authUser == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "未登录");
        }
        return authUser;
    }

    private void requireReserveRole(String roleCode) {
        if (!RESERVE_ROLES.contains(roleCode)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "当前角色不能预约自习座位");
        }
    }

    private SeatReservationVo fillStatusText(SeatReservationVo vo) {
        if (vo != null) {
            vo.setStatusText(STATUS_TEXTS.getOrDefault(vo.getStatus(), vo.getStatus()));
        }
        return vo;
    }
}
