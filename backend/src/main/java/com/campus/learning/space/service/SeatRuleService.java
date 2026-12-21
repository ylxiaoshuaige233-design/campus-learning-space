package com.campus.learning.space.service;

import com.campus.learning.space.vo.SeatRuleVo;

/**
 * 座位预约规则读取。数据来自 sys_config，值为 NULL 时使用回退值。
 */
public interface SeatRuleService {

    SeatRuleVo current();

    /**
     * 暂离最长时限（分钟）。
     * 只读取 sys_config.temp_leave_minutes；为空或非法时返回 null，不提供任何默认值。
     */
    Integer tempLeaveMinutesOrNull();
}
