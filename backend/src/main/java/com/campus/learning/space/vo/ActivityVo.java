package com.campus.learning.space.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 学习活动展示对象。
 * 教师列表、学生列表与学生详情共用；空字段表示当前角色不适用。
 */
@Data
public class ActivityVo {

    private Long id;

    private String title;

    private String activityType;

    private String activityTypeText;

    private Long organizerId;

    private String organizerName;

    private Long roomId;

    private String buildingName;

    private String roomName;

    private String roomType;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private Integer capacity;

    private LocalDateTime enrollDeadline;

    private String joinCondition;

    private String status;

    private String statusText;

    private String description;

    private Integer approvedCount;

    private Integer pendingCount;

    private Integer signedCount;

    private Integer feedbackCount;

    private LocalDateTime createdAt;

    private Boolean canCancel;

    private Boolean canEnroll;

    private Boolean canCancelEnrollment;

    private Boolean canSign;

    private Boolean canFeedback;

    private Long myEnrollmentId;

    private String myEnrollmentStatus;

    private String myEnrollmentRemark;

    private Boolean mySigned;

    private String myFeedbackContent;

    /** 学生详情返回签到任务与窗口 */
    private ActivitySignTaskVo signTask;
}
