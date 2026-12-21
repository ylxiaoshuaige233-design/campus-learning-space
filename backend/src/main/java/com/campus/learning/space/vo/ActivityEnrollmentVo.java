package com.campus.learning.space.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 活动报名展示对象。
 */
@Data
public class ActivityEnrollmentVo {

    private Long id;

    private Long activityId;

    private Long studentId;

    private String studentName;

    private String studentNo;

    private String status;

    private String statusText;

    private LocalDateTime applyTime;

    private LocalDateTime reviewTime;

    private String reviewRemark;
}
