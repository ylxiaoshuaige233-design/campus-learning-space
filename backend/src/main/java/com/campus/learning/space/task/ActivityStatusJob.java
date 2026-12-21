package com.campus.learning.space.task;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.learning.space.entity.Activity;
import com.campus.learning.space.entity.ActivitySignTask;
import com.campus.learning.space.entity.RoomOccupation;
import com.campus.learning.space.mapper.ActivityMapper;
import com.campus.learning.space.mapper.ActivitySignTaskMapper;
import com.campus.learning.space.mapper.RoomOccupationMapper;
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
 * 学习活动状态任务。
 *
 * 每 60 秒：
 * 1. 把已到结束时间且仍为 PUBLISHED 的活动改为 FINISHED，并只删除本活动的 ACTIVITY 占用；
 * 2. 推进签到任务状态 READY → OPEN → CLOSED。
 *
 * 全部使用条件更新，重复执行幂等；与课堂签到的关闭任务互不影响。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ActivityStatusJob {

    private static final String STATUS_PUBLISHED = "PUBLISHED";
    private static final String STATUS_FINISHED = "FINISHED";
    private static final String TASK_READY = "READY";
    private static final String TASK_OPEN = "OPEN";
    private static final String TASK_CLOSED = "CLOSED";
    private static final String SOURCE_TYPE_ACTIVITY = "ACTIVITY";
    private static final int BATCH_SIZE = 200;

    private final ActivityMapper activityMapper;
    private final ActivitySignTaskMapper signTaskMapper;
    private final RoomOccupationMapper roomOccupationMapper;
    private final SystemMapper systemMapper;
    private final PlatformTransactionManager transactionManager;

    @Scheduled(fixedDelayString = "${activity.status.delay-ms:60000}",
            initialDelayString = "${activity.status.initial-delay-ms:25000}")
    public void scan() {
        LocalDateTime dbNow = systemMapper.selectNow();

        List<Long> candidateIds = activityMapper.selectReleaseCandidateIds(dbNow, BATCH_SIZE);
        if (!candidateIds.isEmpty()) {
            TransactionTemplate template = new TransactionTemplate(transactionManager);
            for (Long id : candidateIds) {
                try {
                    template.executeWithoutResult(status -> finishOne(id, dbNow));
                } catch (Exception ex) {
                    log.error("活动自动结束失败: id={}", id, ex);
                }
            }
        }

        try {
            signTaskMapper.update(null, Wrappers.<ActivitySignTask>lambdaUpdate()
                    .eq(ActivitySignTask::getStatus, TASK_READY)
                    .le(ActivitySignTask::getOpenTime, dbNow)
                    .gt(ActivitySignTask::getCloseTime, dbNow)
                    .set(ActivitySignTask::getStatus, TASK_OPEN));
            signTaskMapper.update(null, Wrappers.<ActivitySignTask>lambdaUpdate()
                    .in(ActivitySignTask::getStatus, TASK_READY, TASK_OPEN)
                    .le(ActivitySignTask::getCloseTime, dbNow)
                    .set(ActivitySignTask::getStatus, TASK_CLOSED));
        } catch (Exception ex) {
            log.error("活动签到任务状态推进失败", ex);
        }
    }

    private void finishOne(Long id, LocalDateTime dbNow) {
        Activity activity = activityMapper.selectByIdForUpdate(id);
        if (activity == null || !STATUS_PUBLISHED.equals(activity.getStatus())) {
            return;
        }
        if (activity.getEndTime().isAfter(dbNow)) {
            return;
        }

        int updated = activityMapper.update(null, Wrappers.<Activity>lambdaUpdate()
                .eq(Activity::getId, id)
                .eq(Activity::getStatus, STATUS_PUBLISHED)
                .set(Activity::getStatus, STATUS_FINISHED));
        if (updated == 0) {
            return;
        }

        int removed = roomOccupationMapper.delete(Wrappers.<RoomOccupation>lambdaQuery()
                .eq(RoomOccupation::getSourceType, SOURCE_TYPE_ACTIVITY)
                .eq(RoomOccupation::getSourceId, id));
        log.info("活动到期结束: id={}, removedOccupations={}", id, removed);
    }
}
