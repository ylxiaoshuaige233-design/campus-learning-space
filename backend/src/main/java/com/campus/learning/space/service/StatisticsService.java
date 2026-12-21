package com.campus.learning.space.service;

import com.campus.learning.space.vo.StatisticsOverviewVo;
import com.campus.learning.space.vo.StatisticsTrendVo;

/**
 * 管理端统计服务，全部基于真实表实时聚合。
 */
public interface StatisticsService {

    StatisticsOverviewVo overview(String startDate, String endDate);

    StatisticsTrendVo trends();
}
