package com.campus.learning.space.mapper;

import com.campus.learning.space.vo.DbHealthVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

/**
 * 系统级查询 Mapper，用于健康检查等不依赖业务表的探测。
 */
@Mapper
public interface SystemMapper {

    /**
     * 查询当前数据库名与 MySQL 版本。用于验证数据源确实连上了目标库。
     */
    @Select("SELECT DATABASE() AS databaseName, VERSION() AS version")
    DbHealthVo selectDatabaseInfo();

    /**
     * 数据库当前时间。V2 的签到、暂离、返回、结束与超时任务统一使用该时间，
     * 避免 Java 本地时钟与 MySQL 时钟不一致导致边界判断偏差。
     */
    @Select("SELECT NOW()")
    LocalDateTime selectNow();
}
