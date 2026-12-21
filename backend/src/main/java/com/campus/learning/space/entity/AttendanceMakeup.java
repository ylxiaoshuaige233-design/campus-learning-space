package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 补签申请，对应表 attendance_makeup。
 */
@Data
@TableName("attendance_makeup")
public class AttendanceMakeup {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long taskId;

    private Long studentId;

    /** 审批通过后回填的出勤记录主键 */
    private Long recordId;

    private String reason;

    /** PENDING / APPROVED / REJECTED */
    private String status;

    private Long reviewerId;

    private LocalDateTime reviewTime;

    private String reviewRemark;

    private LocalDateTime createdAt;
}
