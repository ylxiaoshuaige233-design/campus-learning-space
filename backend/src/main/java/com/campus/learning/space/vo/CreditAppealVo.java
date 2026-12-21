package com.campus.learning.space.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 信用申诉展示对象，管理端列表与审核结果复用。
 */
@Data
public class CreditAppealVo {

    private Long id;

    private Long eventId;

    private Long studentId;

    private String studentName;

    private String studentUserNo;

    private String eventType;

    private String eventTypeText;

    private LocalDateTime occurTime;

    private String reason;

    private String status;

    private String statusText;

    private LocalDateTime createdAt;

    private Long handlerId;

    private String handlerName;

    private LocalDateTime handleTime;

    private String handleRemark;

    private String actionStatus;

    private String actionStatusText;

    private Integer scoreDelta;
}
