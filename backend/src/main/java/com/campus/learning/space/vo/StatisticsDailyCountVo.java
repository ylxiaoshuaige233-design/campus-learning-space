package com.campus.learning.space.vo;

import lombok.Data;

/**
 * 按天趋势计数。
 */
@Data
public class StatisticsDailyCountVo {

    private String statDate;

    private Long total;
}
