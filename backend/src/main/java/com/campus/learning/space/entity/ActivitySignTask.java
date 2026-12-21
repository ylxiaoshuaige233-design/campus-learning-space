package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 活动签到任务，对应表 activity_sign_task。
 * 一个活动最多一条，唯一键 uk_sign_activity。
 */
@Data
@TableName("activity_sign_task")
public class ActivitySignTask {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long activityId;

    private Long organizerId;

    private LocalDateTime openTime;

    private LocalDateTime closeTime;

    /** READY / OPEN / CLOSED */
    private String status;
}
