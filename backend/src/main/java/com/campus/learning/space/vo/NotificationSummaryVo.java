package com.campus.learning.space.vo;

import lombok.Data;

/**
 * 个人通知统计。
 */
@Data
public class NotificationSummaryVo {

    private Long unreadCount;

    private Long totalCount;
}
