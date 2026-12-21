package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 课堂签到任务，对应表 attendance_task。
 * 表上只保存当前有效令牌，刷新后旧令牌立即失效。
 */
@Data
@TableName("attendance_task")
public class AttendanceTask {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long courseSessionId;

    /** 冗余负责教师，写入时校验与 course.teacher_id 一致 */
    private Long teacherId;

    private Integer lateAfterMinutes;

    private LocalDateTime openTime;

    private LocalDateTime closeTime;

    private String tokenValue;

    private LocalDateTime tokenExpireAt;

    private Integer refreshSeconds;

    /** OPEN / CLOSED */
    private String status;
}
