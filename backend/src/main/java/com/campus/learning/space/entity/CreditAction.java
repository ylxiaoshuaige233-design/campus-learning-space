package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 信用处置，对应表 credit_action。
 * 一个事件最多一条处置；撤销后只改状态，不删除记录。
 */
@Data
@TableName("credit_action")
public class CreditAction {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long eventId;

    /** 分值变化；Q4 未确认时允许为空 */
    private Integer scoreDelta;

    /** 预约限制截止时间，可空 */
    private LocalDateTime restrictUntil;

    /** VALID / REVOKED */
    private String status;

    private Long revokedByAppealId;

    private LocalDateTime revokeTime;
}
