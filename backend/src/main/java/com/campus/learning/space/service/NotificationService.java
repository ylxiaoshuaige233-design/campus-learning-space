package com.campus.learning.space.service;

import com.campus.learning.space.vo.NotificationSummaryVo;
import com.campus.learning.space.vo.NotificationVo;

import java.util.List;

/**
 * 个人通知服务。
 */
public interface NotificationService {

    List<NotificationVo> list(String category, String readFlag);

    NotificationSummaryVo summary();

    NotificationVo detail(Long id);

    NotificationVo markRead(Long id);

    int markAllRead();

    /**
     * 由业务事件写入一条个人通知，供审核、受理等状态变更在同一事务内调用。
     * 按「接收人 + 分类 + 业务类型 + 业务主键 + 标题」幂等，重复调用不会产生重复通知。
     */
    void createBusinessNotification(Long userId, String category, String title,
                                    String content, String bizType, Long bizId);
}
