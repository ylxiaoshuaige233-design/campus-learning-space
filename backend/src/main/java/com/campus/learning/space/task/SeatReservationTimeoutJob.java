package com.campus.learning.space.task;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.learning.space.entity.CreditEvent;
import com.campus.learning.space.entity.SeatOccupation;
import com.campus.learning.space.entity.SeatReservation;
import com.campus.learning.space.entity.SeatReservationLog;
import com.campus.learning.space.entity.SeatUserSlot;
import com.campus.learning.space.mapper.CreditEventMapper;
import com.campus.learning.space.mapper.SeatOccupationMapper;
import com.campus.learning.space.mapper.SeatReservationLogMapper;
import com.campus.learning.space.mapper.SeatReservationMapper;
import com.campus.learning.space.mapper.SeatUserSlotMapper;
import com.campus.learning.space.mapper.SystemMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 座位预约超时与到期任务。
 *
 * 三类处理：
 * 1. 未签到超时：WAIT_CHECKIN 且 checkin_deadline 已过 -> RELEASED / NO_SHOW；
 * 2. 暂离超时：TEMP_LEAVE 且行上的 leave_deadline 已过 -> RELEASED / LEAVE_TIMEOUT；
 * 3. 正常到期：IN_USE 或未超暂离期限的 TEMP_LEAVE 到达计划结束 -> FINISHED。
 *
 * 并发与幂等：每条预约独立事务；条件更新同时带 status、lock_version 和与候选查询
 * 完全一致的时间条件，重复扫描或多实例并发时只有一方能更新成功，其余影响行数为 0。
 * 时间统一取数据库 NOW()，不使用 Java 本地时钟。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SeatReservationTimeoutJob {

    private static final String STATUS_WAIT_CHECKIN = "WAIT_CHECKIN";
    private static final String STATUS_IN_USE = "IN_USE";
    private static final String STATUS_TEMP_LEAVE = "TEMP_LEAVE";
    private static final String STATUS_FINISHED = "FINISHED";
    private static final String STATUS_RELEASED = "RELEASED";

    private static final String REASON_NO_SHOW = "NO_SHOW";
    private static final String REASON_LEAVE_TIMEOUT = "LEAVE_TIMEOUT";

    /** seat_reservation_log.operator_id 外键 sys_user.id；DDL 允许超时任务使用系统账号 */
    private static final long SYSTEM_OPERATOR_ID = 1L;

    private static final int BATCH_SIZE = 200;

    private final SeatReservationMapper seatReservationMapper;
    private final SeatOccupationMapper seatOccupationMapper;
    private final SeatUserSlotMapper seatUserSlotMapper;
    private final SeatReservationLogMapper seatReservationLogMapper;
    private final CreditEventMapper creditEventMapper;
    private final SystemMapper systemMapper;
    private final PlatformTransactionManager transactionManager;

    @Scheduled(fixedDelayString = "${seat.timeout.scan-delay-ms:30000}",
            initialDelayString = "${seat.timeout.initial-delay-ms:15000}")
    public void scan() {
        LocalDateTime dbNow = systemMapper.selectNow();
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        releaseNoShow(dbNow, template);
        releaseLeaveTimeout(dbNow, template);
        completeExpired(dbNow, template);
    }

    private void releaseNoShow(LocalDateTime dbNow, TransactionTemplate template) {
        List<SeatReservation> candidates = seatReservationMapper.selectList(
                Wrappers.<SeatReservation>lambdaQuery()
                        .eq(SeatReservation::getStatus, STATUS_WAIT_CHECKIN)
                        .lt(SeatReservation::getCheckinDeadline, dbNow)
                        .orderByAsc(SeatReservation::getId)
                        .last("LIMIT " + BATCH_SIZE));
        for (SeatReservation reservation : candidates) {
            executeQuietly(template, reservation.getId(), () -> {
                int updated = seatReservationMapper.update(null,
                        Wrappers.<SeatReservation>lambdaUpdate()
                                .eq(SeatReservation::getId, reservation.getId())
                                .eq(SeatReservation::getStatus, STATUS_WAIT_CHECKIN)
                                .eq(SeatReservation::getLockVersion, reservation.getLockVersion())
                                .lt(SeatReservation::getCheckinDeadline, dbNow)
                                .set(SeatReservation::getStatus, STATUS_RELEASED)
                                .set(SeatReservation::getReleaseReason, REASON_NO_SHOW)
                                .setSql("lock_version = lock_version + 1"));
                if (updated == 0) {
                    return;
                }
                int released = releaseAllOccupations(reservation.getId());
                writeLog(reservation.getId(), "RELEASE", "超时未签到，自动释放，释放占用 " + released + " 条");
                createCreditEvent(reservation.getUserId(), "SEAT_NO_SHOW", reservation.getId(), dbNow);
                log.info("未签到自动释放: reservationId={}, userId={}, released={}",
                        reservation.getId(), reservation.getUserId(), released);
            });
        }
    }

    private void releaseLeaveTimeout(LocalDateTime dbNow, TransactionTemplate template) {
        // 只看行上已经写入的 leave_deadline；当前配置是否为空不影响存量截止时间
        List<SeatReservation> candidates = seatReservationMapper.selectList(
                Wrappers.<SeatReservation>lambdaQuery()
                        .eq(SeatReservation::getStatus, STATUS_TEMP_LEAVE)
                        .isNotNull(SeatReservation::getLeaveDeadline)
                        .lt(SeatReservation::getLeaveDeadline, dbNow)
                        .orderByAsc(SeatReservation::getId)
                        .last("LIMIT " + BATCH_SIZE));
        for (SeatReservation reservation : candidates) {
            executeQuietly(template, reservation.getId(), () -> {
                int updated = seatReservationMapper.update(null,
                        Wrappers.<SeatReservation>lambdaUpdate()
                                .eq(SeatReservation::getId, reservation.getId())
                                .eq(SeatReservation::getStatus, STATUS_TEMP_LEAVE)
                                .eq(SeatReservation::getLockVersion, reservation.getLockVersion())
                                .isNotNull(SeatReservation::getLeaveDeadline)
                                .lt(SeatReservation::getLeaveDeadline, dbNow)
                                .set(SeatReservation::getStatus, STATUS_RELEASED)
                                .set(SeatReservation::getReleaseReason, REASON_LEAVE_TIMEOUT)
                                .setSql("lock_version = lock_version + 1"));
                if (updated == 0) {
                    return;
                }
                int released = releaseAllOccupations(reservation.getId());
                writeLog(reservation.getId(), "RELEASE", "暂离超时，自动释放，释放占用 " + released + " 条");
                createCreditEvent(reservation.getUserId(), "TEMP_LEAVE_TIMEOUT", reservation.getId(), dbNow);
                log.info("暂离超时自动释放: reservationId={}, userId={}, released={}",
                        reservation.getId(), reservation.getUserId(), released);
            });
        }
    }

    private void completeExpired(LocalDateTime dbNow, TransactionTemplate template) {
        List<SeatReservation> candidates = seatReservationMapper.selectList(
                Wrappers.<SeatReservation>lambdaQuery()
                        .in(SeatReservation::getStatus, List.of(STATUS_IN_USE, STATUS_TEMP_LEAVE))
                        .apply("TIMESTAMP(reserve_date, end_time) <= {0}", dbNow)
                        .and(w -> w.eq(SeatReservation::getStatus, STATUS_IN_USE)
                                .or()
                                .isNull(SeatReservation::getLeaveDeadline)
                                .or()
                                .ge(SeatReservation::getLeaveDeadline, dbNow))
                        .orderByAsc(SeatReservation::getId)
                        .last("LIMIT " + BATCH_SIZE));
        for (SeatReservation reservation : candidates) {
            executeQuietly(template, reservation.getId(), () -> {
                LocalDateTime plannedEnd = LocalDateTime.of(reservation.getReserveDate(), reservation.getEndTime());
                LambdaUpdateWrapper<SeatReservation> wrapper = Wrappers.<SeatReservation>lambdaUpdate()
                        .eq(SeatReservation::getId, reservation.getId())
                        .eq(SeatReservation::getStatus, reservation.getStatus())
                        .eq(SeatReservation::getLockVersion, reservation.getLockVersion())
                        .apply("TIMESTAMP(reserve_date, end_time) <= {0}", dbNow);
                if (STATUS_TEMP_LEAVE.equals(reservation.getStatus())) {
                    wrapper.and(w -> w.isNull(SeatReservation::getLeaveDeadline)
                            .or()
                            .ge(SeatReservation::getLeaveDeadline, dbNow));
                }
                wrapper.set(SeatReservation::getStatus, STATUS_FINISHED)
                        .set(SeatReservation::getActualEndTime, plannedEnd)
                        .setSql("lock_version = lock_version + 1");

                int updated = seatReservationMapper.update(null, wrapper);
                if (updated == 0) {
                    return;
                }
                int released = releaseAllOccupations(reservation.getId());
                writeLog(reservation.getId(), "FINISH", "到达计划结束时间，自动完成，释放占用 " + released + " 条");
                log.info("正常到期自动完成: reservationId={}, userId={}, released={}",
                        reservation.getId(), reservation.getUserId(), released);
            });
        }
    }

    private void executeQuietly(TransactionTemplate template, Long reservationId, Runnable action) {
        try {
            template.executeWithoutResult(status -> action.run());
        } catch (Exception ex) {
            log.error("座位预约超时任务处理失败: reservationId={}", reservationId, ex);
        }
    }

    private int releaseAllOccupations(Long reservationId) {
        int occupations = seatOccupationMapper.delete(
                Wrappers.<SeatOccupation>lambdaQuery().eq(SeatOccupation::getReservationId, reservationId));
        int userSlots = seatUserSlotMapper.delete(
                Wrappers.<SeatUserSlot>lambdaQuery().eq(SeatUserSlot::getReservationId, reservationId));
        return occupations + userSlots;
    }

    private void writeLog(Long reservationId, String action, String remark) {
        SeatReservationLog logRow = new SeatReservationLog();
        logRow.setReservationId(reservationId);
        logRow.setAction(action);
        logRow.setOperatorId(SYSTEM_OPERATOR_ID);
        logRow.setRemark(remark);
        seatReservationLogMapper.insert(logRow);
    }

    /**
     * 只记录事件。Q4 未确认前不写 credit_action、不计算分值、不修改任何余额。
     */
    private void createCreditEvent(Long userId, String eventType, Long reservationId, LocalDateTime occurTime) {
        CreditEvent event = new CreditEvent();
        event.setUserId(userId);
        event.setEventType(eventType);
        event.setSourceType("SEAT_RESERVATION");
        event.setSourceId(reservationId);
        event.setOccurTime(occurTime);
        try {
            creditEventMapper.insert(event);
        } catch (DuplicateKeyException ex) {
            log.info("信用事件已存在，跳过: eventType={}, sourceId={}", eventType, reservationId);
        }
    }
}
