package com.campus.learning.space.task;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.learning.space.entity.RoomOccupation;
import com.campus.learning.space.entity.RoomReservation;
import com.campus.learning.space.mapper.RoomOccupationMapper;
import com.campus.learning.space.mapper.RoomReservationMapper;
import com.campus.learning.space.mapper.SystemMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 教室预约到期自动结束。
 *
 * 每 60 秒扫描已到结束时间且仍为 APPROVED 的预约，逐条在独立事务内：
 * 1. 锁定预约行，复核状态与结束时间；
 * 2. 条件更新 APPROVED → FINISHED，写入 actual_end_time 与 release_reason='ENDED'；
 * 3. 只删除 source_type='ROOM_RESERVATION' 且 source_id 等于本预约主键的占用。
 *
 * 重复执行不会重复删除，也不会改变已进入终态的预约。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RoomReservationReleaseJob {

    private static final String STATUS_APPROVED = "APPROVED";
    private static final String STATUS_FINISHED = "FINISHED";
    private static final String SOURCE_TYPE_RESERVATION = "ROOM_RESERVATION";
    private static final String RELEASE_REASON_ENDED = "ENDED";
    private static final int BATCH_SIZE = 200;

    private final RoomReservationMapper roomReservationMapper;
    private final RoomOccupationMapper roomOccupationMapper;
    private final SystemMapper systemMapper;
    private final PlatformTransactionManager transactionManager;

    @Scheduled(fixedDelayString = "${room.reservation.release-delay-ms:60000}",
            initialDelayString = "${room.reservation.release-initial-delay-ms:20000}")
    public void scan() {
        LocalDateTime dbNow = systemMapper.selectNow();
        List<Long> candidateIds = roomReservationMapper.selectReleaseCandidateIds(dbNow, BATCH_SIZE);
        if (candidateIds.isEmpty()) {
            return;
        }

        TransactionTemplate template = new TransactionTemplate(transactionManager);
        for (Long id : candidateIds) {
            try {
                template.executeWithoutResult(status -> releaseOne(id, dbNow));
            } catch (Exception ex) {
                log.error("教室预约到期释放失败: id={}", id, ex);
            }
        }
    }

    private void releaseOne(Long id, LocalDateTime dbNow) {
        RoomReservation reservation = roomReservationMapper.selectByIdForUpdate(id);
        if (reservation == null || !STATUS_APPROVED.equals(reservation.getStatus())) {
            return;
        }
        LocalDateTime endAt = LocalDateTime.of(reservation.getReserveDate(), reservation.getEndTime());
        if (endAt.isAfter(dbNow)) {
            return;
        }

        int updated = roomReservationMapper.update(null,
                Wrappers.<RoomReservation>lambdaUpdate()
                        .eq(RoomReservation::getId, id)
                        .eq(RoomReservation::getStatus, STATUS_APPROVED)
                        .set(RoomReservation::getStatus, STATUS_FINISHED)
                        .set(RoomReservation::getActualEndTime, endAt)
                        .set(RoomReservation::getReleaseReason, RELEASE_REASON_ENDED));
        if (updated == 0) {
            return;
        }

        int removed = roomOccupationMapper.delete(Wrappers.<RoomOccupation>lambdaQuery()
                .eq(RoomOccupation::getSourceType, SOURCE_TYPE_RESERVATION)
                .eq(RoomOccupation::getSourceId, id));
        log.info("教室预约到期结束: id={}, actualEndTime={}, removedOccupations={}",
                id, endAt, removed);
    }
}
