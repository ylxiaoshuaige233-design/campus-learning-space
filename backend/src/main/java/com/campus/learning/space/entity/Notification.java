package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 个人站内通知，对应表 notification。
 */
@Data
@TableName("notification")
public class Notification {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    /** AUDIT / CHECKIN / RESERVATION / REPAIR / ACTIVITY / CREDIT */
    private String category;

    private String title;

    private String content;

    private String bizType;

    private Long bizId;

    /** 0 未读 / 1 已读 */
    private Integer readFlag;

    private LocalDateTime createdAt;
}
