package com.campus.learning.space.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 信用事件列表 / 详情展示对象。
 */
@Data
public class CreditEventVo {

    private Long id;

    private Long userId;

    private String studentName;

    private String studentUserNo;

    private String eventType;

    private String eventTypeText;

    private String sourceType;

    private String sourceTypeText;

    private Long sourceId;

    private LocalDateTime occurTime;

    private CreditActionVo action;

    private CreditAppealVo appeal;

    /** 当前查看人是否可以对本人事件提交申诉 */
    private Boolean canAppeal;

    /** 管理员处置弹窗使用：本次按配置应扣分值（可空） */
    private Integer deductScore;

    private Boolean deductConfigured;

    private CreditSourceVo sourceDetail;
}
