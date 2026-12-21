package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 信用事件，对应表 credit_event。
 * 本轮只记录事件本身（未签到、暂离超时），不写 credit_action、不计算分值。
 */
@Data
@TableName("credit_event")
public class CreditEvent {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    /** SEAT_NO_SHOW / TEMP_LEAVE_TIMEOUT */
    private String eventType;

    /** 本轮固定为 SEAT_RESERVATION */
    private String sourceType;

    /** seat_reservation.id，逻辑引用 */
    private Long sourceId;

    private LocalDateTime occurTime;
}
