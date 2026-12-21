package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 出勤结果，对应表 attendance_record。
 * uk_task_student 保证同一任务同一学生只有一条记录。
 */
@Data
@TableName("attendance_record")
public class AttendanceRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long taskId;

    private Long studentId;

    /** NORMAL / LATE / ABSENT / LEAVE / MAKEUP */
    private String resultStatus;

    private LocalDateTime signTime;

    private String usedToken;

    private LocalDateTime updatedAt;
}
