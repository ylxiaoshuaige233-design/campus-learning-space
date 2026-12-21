package com.campus.learning.space.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 个人通知展示对象。
 */
@Data
public class NotificationVo {

    private Long id;

    private String category;

    private String categoryText;

    private String title;

    private String content;

    private String bizType;

    private Long bizId;

    private Integer readFlag;

    private LocalDateTime createdAt;
}
