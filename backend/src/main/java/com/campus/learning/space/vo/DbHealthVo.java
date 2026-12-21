package com.campus.learning.space.vo;

import lombok.Data;

/**
 * 数据库健康状态。字段由 SQL 查询结果直接映射。
 */
@Data
public class DbHealthVo {

    /** 当前连接的数据库名 */
    private String databaseName;

    /** MySQL 版本 */
    private String version;

    /** 探测结果，UP 表示查询成功 */
    private String status;
}
