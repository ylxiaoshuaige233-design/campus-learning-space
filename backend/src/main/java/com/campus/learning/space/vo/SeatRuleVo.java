package com.campus.learning.space.vo;

import lombok.Data;

/**
 * 座位预约规则。sys_config 中对应键为 NULL 时使用回退值，
 * 回退值在 SeatRuleServiceImpl 中集中说明。
 */
@Data
public class SeatRuleVo {

    /** 时间槽粒度（分钟） */
    private Integer slotMinutes;

    /** 签到期限（分钟，从预约开始时间起算） */
    private Integer checkinMinutes;

    /** 单次预约最长跨度（分钟） */
    private Integer maxMinutes;

    /** 可提前预约天数 */
    private Integer advanceDays;

    /** 每日最多预约次数 */
    private Integer dailyLimit;
}
