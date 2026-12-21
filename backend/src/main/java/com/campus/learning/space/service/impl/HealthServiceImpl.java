package com.campus.learning.space.service.impl;

import com.campus.learning.space.common.ResultCode;
import com.campus.learning.space.exception.BusinessException;
import com.campus.learning.space.mapper.SystemMapper;
import com.campus.learning.space.service.HealthService;
import com.campus.learning.space.vo.DbHealthVo;
import com.campus.learning.space.vo.HealthVo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 健康检查实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HealthServiceImpl implements HealthService {

    private final SystemMapper systemMapper;

    @Value("${spring.application.name:campus-learning-space}")
    private String applicationName;

    @Override
    public HealthVo health() {
        return new HealthVo("UP", applicationName, LocalDateTime.now());
    }

    @Override
    public DbHealthVo databaseHealth() {
        try {
            DbHealthVo vo = systemMapper.selectDatabaseInfo();
            if (vo == null) {
                throw new BusinessException(ResultCode.DATABASE_UNAVAILABLE, "数据库探测未返回结果");
            }
            vo.setStatus("UP");
            log.debug("数据库健康检查通过: database={}, version={}", vo.getDatabaseName(), vo.getVersion());
            return vo;
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            // 密码未配置、MySQL 未启动、库不存在都会走到这里，不向调用方暴露连接串细节
            Throwable root = ex;
            while (root.getCause() != null && root.getCause() != root) {
                root = root.getCause();
            }
            log.error("数据库健康检查失败: {} -> {}", ex.getClass().getSimpleName(), root.getMessage());
            throw new BusinessException(ResultCode.DATABASE_UNAVAILABLE, "数据库连接不可用，请检查 DB_PASSWORD 环境变量与 MySQL 服务状态");
        }
    }
}
