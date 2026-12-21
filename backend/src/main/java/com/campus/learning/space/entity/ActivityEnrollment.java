package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 活动报名，对应表 activity_enrollment。
 */
@Data
@TableName("activity_enrollment")
public class ActivityEnrollment {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long activityId;

    private Long studentId;

    /** PENDING / APPROVED / REJECTED / CANCELLED */
    private String status;

    private LocalDateTime applyTime;

    private LocalDateTime reviewTime;

    private String reviewRemark;
}
