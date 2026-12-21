package com.campus.learning.space.controller;

import com.campus.learning.space.common.Result;
import com.campus.learning.space.service.StatisticsService;
import com.campus.learning.space.vo.StatisticsOverviewVo;
import com.campus.learning.space.vo.StatisticsTrendVo;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理员数据统计。
 */
@RestController
@RequestMapping("/api/admin/statistics")
@RequiredArgsConstructor
public class AdminStatisticsController {

    private final StatisticsService statisticsService;

    @GetMapping("/overview")
    public Result<StatisticsOverviewVo> overview(@RequestParam(required = false) String startDate,
                                                 @RequestParam(required = false) String endDate) {
        return Result.success(statisticsService.overview(startDate, endDate));
    }

    @GetMapping("/trends")
    public Result<StatisticsTrendVo> trends() {
        return Result.success(statisticsService.trends());
    }
}
