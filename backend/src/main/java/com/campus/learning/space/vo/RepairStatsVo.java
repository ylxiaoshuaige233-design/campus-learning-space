package com.campus.learning.space.vo;

import lombok.Data;

/**
 * 管理端报修状态统计。
 */
@Data
public class RepairStatsVo {

    private Long pendingCount = 0L;

    private Long processingCount = 0L;

    private Long doneCount = 0L;

    private Long closedCount = 0L;

    private Long totalCount = 0L;
}
