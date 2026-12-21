package com.campus.learning.space.task;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.learning.space.entity.AttendanceTask;
import com.campus.learning.space.mapper.AttendanceRecordMapper;
import com.campus.learning.space.mapper.AttendanceTaskMapper;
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
 * 课堂签到任务到期处理。
 *
 * 1. 到达 close_time 后把仍为 OPEN 的任务条件更新为 CLOSED；
 * 2. 为名单内没有出勤记录的学生批量插入 ABSENT；
 * 3. 不按 status 过滤候选任务，因此教师提前手动关闭后，
 *    到达原 close_time 仍会生成缺勤；
 * 4. INSERT ... SELECT ... NOT EXISTS 与 uk_task_student 保证重复扫描不重复生成。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AttendanceCloseJob {

    private static final String STATUS_OPEN = "OPEN";
    private static final String STATUS_CLOSED = "CLOSED";
    private static final int BATCH_SIZE = 200;

    private final AttendanceTaskMapper taskMapper;
    private final AttendanceRecordMapper recordMapper;
    private final SystemMapper systemMapper;
    private final PlatformTransactionManager transactionManager;

    @Scheduled(fixedDelayString = "${attendance.close.scan-delay-ms:30000}",
            initialDelayString = "${attendance.close.initial-delay-ms:15000}")
    public void scan() {
        LocalDateTime dbNow = systemMapper.selectNow();
        List<AttendanceTask> candidates = taskMapper.selectList(
                Wrappers.<AttendanceTask>lambdaQuery()
                        .le(AttendanceTask::getCloseTime, dbNow)
                        .orderByAsc(AttendanceTask::getId)
                        .last("LIMIT " + BATCH_SIZE));

        TransactionTemplate template = new TransactionTemplate(transactionManager);
        for (AttendanceTask task : candidates) {
            try {
                template.executeWithoutResult(status -> {
                    taskMapper.update(null, Wrappers.<AttendanceTask>lambdaUpdate()
                            .eq(AttendanceTask::getId, task.getId())
                            .eq(AttendanceTask::getStatus, STATUS_OPEN)
                            .set(AttendanceTask::getStatus, STATUS_CLOSED));
                    int inserted = recordMapper.insertAbsentForTask(task.getId());
                    if (inserted > 0) {
                        log.info("签到任务生成缺勤: taskId={}, absent={}", task.getId(), inserted);
                    }
                });
            } catch (Exception ex) {
                log.error("签到任务到期处理失败: taskId={}", task.getId(), ex);
            }
        }
    }
}
