package com.campus.learning.space.service;

import com.campus.learning.space.vo.DbHealthVo;
import com.campus.learning.space.vo.HealthVo;

/**
 * 健康检查服务。
 */
public interface HealthService {

    /**
     * 服务自身健康状态，不访问数据库。
     */
    HealthVo health();

    /**
     * 数据库健康状态，会真实执行一次查询。
     */
    DbHealthVo databaseHealth();
}
