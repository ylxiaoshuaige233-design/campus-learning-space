package com.campus.learning.space.controller;

import com.campus.learning.space.common.Result;
import com.campus.learning.space.service.HealthService;
import com.campus.learning.space.vo.DbHealthVo;
import com.campus.learning.space.vo.HealthVo;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 健康检查接口。
 */
@RestController
@RequestMapping("/api/health")
@RequiredArgsConstructor
public class HealthController {

    private final HealthService healthService;

    /**
     * 服务存活检查，不访问数据库。
     */
    @GetMapping
    public Result<HealthVo> health() {
        return Result.success(healthService.health());
    }

    /**
     * 数据库连通性检查，会真实执行 SELECT DATABASE(), VERSION()。
     */
    @GetMapping("/db")
    public Result<DbHealthVo> databaseHealth() {
        return Result.success(healthService.databaseHealth());
    }
}
