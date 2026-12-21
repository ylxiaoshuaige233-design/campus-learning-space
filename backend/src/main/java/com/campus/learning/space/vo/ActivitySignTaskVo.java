package com.campus.learning.space.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 活动签到任务展示对象。
 */
@Data
public class ActivitySignTaskVo {

    private Long id;

    private Long activityId;

    private LocalDateTime openTime;

    private LocalDateTime closeTime;

    private String status;

    private String statusText;

    private Integer signedCount;
}
