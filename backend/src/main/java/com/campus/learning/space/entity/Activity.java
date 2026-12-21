package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 学习活动，对应表 activity。
 * 发布即 PUBLISHED，并写入 room_occupation。
 */
@Data
@TableName("activity")
public class Activity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String title;

    /** READING / LECTURE / EXCHANGE */
    private String activityType;

    private Long organizerId;

    private Long roomId;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private Integer capacity;

    private LocalDateTime enrollDeadline;

    private String joinCondition;

    /** PUBLISHED / CANCELLED / FINISHED */
    private String status;

    private Integer lockVersion;

    private String description;

    private LocalDateTime createdAt;
}
