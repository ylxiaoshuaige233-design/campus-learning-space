package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 活动反馈，对应表 activity_feedback。
 * 每个活动每个学生只能提交一次。
 */
@Data
@TableName("activity_feedback")
public class ActivityFeedback {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long activityId;

    private Long studentId;

    private Long enrollmentId;

    private String content;

    private LocalDateTime createdAt;
}
