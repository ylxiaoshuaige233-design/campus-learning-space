package com.campus.learning.space.service.impl;

import com.campus.learning.space.common.AuthUser;
import com.campus.learning.space.common.LoginUserContext;
import com.campus.learning.space.common.ResultCode;
import com.campus.learning.space.entity.Notification;
import com.campus.learning.space.exception.BusinessException;
import com.campus.learning.space.mapper.NotificationMapper;
import com.campus.learning.space.mapper.SystemMapper;
import com.campus.learning.space.service.NotificationService;
import com.campus.learning.space.vo.NotificationSummaryVo;
import com.campus.learning.space.vo.NotificationVo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 个人通知实现。只读 + 标记已读，不发送通知。
 */
@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private static final Set<String> CATEGORIES = Set.of(
            "AUDIT", "CHECKIN", "RESERVATION", "REPAIR", "ACTIVITY", "CREDIT");

    private static final Map<String, String> CATEGORY_TEXTS = Map.of(
            "AUDIT", "审核结果",
            "CHECKIN", "签到提醒",
            "RESERVATION", "预约变更",
            "REPAIR", "报修进度",
            "ACTIVITY", "活动通知",
            "CREDIT", "信用通知");

    private final NotificationMapper notificationMapper;
    private final SystemMapper systemMapper;

    @Override
    public List<NotificationVo> list(String category, String readFlag) {
        AuthUser user = requireLogin();
        String normalizedCategory = normalizeCategory(category);
        Integer normalizedReadFlag = normalizeReadFlag(readFlag);
        List<NotificationVo> rows = notificationMapper.selectMine(
                user.userId(), normalizedCategory, normalizedReadFlag);
        rows.forEach(this::decorate);
        return rows;
    }

    @Override
    public NotificationSummaryVo summary() {
        AuthUser user = requireLogin();
        NotificationSummaryVo summary = new NotificationSummaryVo();
        summary.setUnreadCount(notificationMapper.countUnread(user.userId()));
        summary.setTotalCount(notificationMapper.countAll(user.userId()));
        return summary;
    }

    @Override
    public NotificationVo detail(Long id) {
        AuthUser user = requireLogin();
        Notification row = notificationMapper.selectById(id);
        if (row == null || !user.userId().equals(row.getUserId())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "通知不存在");
        }
        NotificationVo vo = toVo(row);
        decorate(vo);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public NotificationVo markRead(Long id) {
        AuthUser user = requireLogin();
        Notification row = notificationMapper.selectById(id);
        if (row == null || !user.userId().equals(row.getUserId())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "通知不存在");
        }
        notificationMapper.markRead(id, user.userId());
        row.setReadFlag(1);
        NotificationVo vo = toVo(row);
        decorate(vo);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int markAllRead() {
        AuthUser user = requireLogin();
        return notificationMapper.markAllRead(user.userId());
    }

    @Override
    public void createBusinessNotification(Long userId, String category, String title,
                                           String content, String bizType, Long bizId) {
        if (userId == null || bizId == null) {
            return;
        }
        // 同一业务事件只通知一次：重复审核、任务重跑都不会产生重复通知
        if (notificationMapper.countByBiz(userId, category, bizType, bizId, title) > 0) {
            return;
        }
        Notification row = new Notification();
        row.setUserId(userId);
        row.setCategory(category);
        row.setTitle(truncate(title, 128));
        row.setContent(truncate(content, 500));
        row.setBizType(bizType);
        row.setBizId(bizId);
        row.setReadFlag(0);
        row.setCreatedAt(systemMapper.selectNow());
        notificationMapper.insert(row);
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        return value.length() > maxLength ? value.substring(0, maxLength) : value;
    }

    private NotificationVo toVo(Notification row) {
        NotificationVo vo = new NotificationVo();
        vo.setId(row.getId());
        vo.setCategory(row.getCategory());
        vo.setTitle(row.getTitle());
        vo.setContent(row.getContent());
        vo.setBizType(row.getBizType());
        vo.setBizId(row.getBizId());
        vo.setReadFlag(row.getReadFlag());
        vo.setCreatedAt(row.getCreatedAt());
        return vo;
    }

    private void decorate(NotificationVo vo) {
        vo.setCategoryText(CATEGORY_TEXTS.getOrDefault(vo.getCategory(), vo.getCategory()));
    }

    private String normalizeCategory(String category) {
        String value = trimToNull(category);
        if (value == null) {
            return null;
        }
        String upper = value.toUpperCase();
        if (!CATEGORIES.contains(upper)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "通知分类不合法");
        }
        return upper;
    }

    private Integer normalizeReadFlag(String readFlag) {
        String value = trimToNull(readFlag);
        if (value == null) {
            return null;
        }
        if ("0".equals(value)) {
            return 0;
        }
        if ("1".equals(value)) {
            return 1;
        }
        throw new BusinessException(ResultCode.BAD_REQUEST, "已读筛选不合法");
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private AuthUser requireLogin() {
        AuthUser user = LoginUserContext.get();
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "未登录");
        }
        return user;
    }
}
