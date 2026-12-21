package com.campus.learning.space.vo;

import lombok.Data;

/**
 * 状态分组计数，供 RepairStatsVo 汇总。
 */
@Data
public class RepairStatusCountVo {

    private String status;

    private Long total;
}
