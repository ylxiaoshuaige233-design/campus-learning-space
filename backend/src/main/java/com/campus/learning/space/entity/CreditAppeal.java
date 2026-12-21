package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 信用申诉，对应表 credit_appeal。
 * 一个事件最多一条申诉；驳回后不能重复申诉。
 */
@Data
@TableName("credit_appeal")
public class CreditAppeal {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long eventId;

    private Long studentId;

    private String reason;

    /** PENDING / APPROVED / REJECTED */
    private String status;

    private Long handlerId;

    private LocalDateTime handleTime;

    private String handleRemark;

    private LocalDateTime createdAt;
}
