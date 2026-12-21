package com.campus.learning.space.service.impl;

import com.campus.learning.space.common.AuthUser;
import com.campus.learning.space.common.LoginUserContext;
import com.campus.learning.space.common.ResultCode;
import com.campus.learning.space.dto.CreateAnnouncementRequest;
import com.campus.learning.space.dto.UpdateAnnouncementRequest;
import com.campus.learning.space.entity.Announcement;
import com.campus.learning.space.entity.OperationLog;
import com.campus.learning.space.exception.BusinessException;
import com.campus.learning.space.mapper.AnnouncementMapper;
import com.campus.learning.space.mapper.OperationLogMapper;
import com.campus.learning.space.mapper.SystemMapper;
import com.campus.learning.space.service.AnnouncementService;
import com.campus.learning.space.vo.AnnouncementVo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 公告实现。发布/下架使用行锁 + 条件更新，并写操作日志。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AnnouncementServiceImpl implements AnnouncementService {

    private static final String STATUS_DRAFT = "DRAFT";
    private static final String STATUS_PUBLISHED = "PUBLISHED";
    private static final String STATUS_WITHDRAWN = "WITHDRAWN";
    private static final Set<String> STATUSES = Set.of(STATUS_DRAFT, STATUS_PUBLISHED, STATUS_WITHDRAWN);

    private static final Map<String, String> STATUS_TEXTS = Map.of(
            STATUS_DRAFT, "草稿",
            STATUS_PUBLISHED, "已发布",
            STATUS_WITHDRAWN, "已下架");

    private static final String BIZ_ANNOUNCEMENT = "ANNOUNCEMENT";

    private final AnnouncementMapper announcementMapper;
    private final OperationLogMapper operationLogMapper;
    private final SystemMapper systemMapper;

    @Override
    public List<AnnouncementVo> listPublic(String keyword) {
        requireLogin();
        List<AnnouncementVo> rows = announcementMapper.selectPublic(trimToNull(keyword));
        decorate(rows);
        return rows;
    }

    @Override
    public AnnouncementVo detail(Long id) {
        AuthUser user = requireLogin();
        AnnouncementVo row = announcementMapper.selectDetail(id);
        if (row == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "公告不存在");
        }
        if (!isAdmin(user) && !STATUS_PUBLISHED.equals(row.getStatus())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "公告不存在");
        }
        row.setStatusText(STATUS_TEXTS.getOrDefault(row.getStatus(), row.getStatus()));
        return row;
    }

    @Override
    public List<AnnouncementVo> adminList(String status, String keyword) {
        requireAdmin("仅管理员可以查看全部公告");
        String normalizedStatus = normalizeStatus(status);
        List<AnnouncementVo> rows = announcementMapper.selectAdmin(normalizedStatus, trimToNull(keyword));
        decorate(rows);
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AnnouncementVo create(CreateAnnouncementRequest request) {
        AuthUser admin = requireAdmin("仅管理员可以发布公告");
        String title = requireText(request.getTitle(), "请填写公告标题", 128);
        String content = requireText(request.getContent(), "请填写公告正文", 2000);
        boolean publishNow = Boolean.TRUE.equals(request.getPublishNow());

        LocalDateTime now = systemMapper.selectNow();
        Announcement row = new Announcement();
        row.setPublisherId(admin.userId());
        row.setTitle(title);
        row.setContent(content);
        row.setStatus(publishNow ? STATUS_PUBLISHED : STATUS_DRAFT);
        row.setPublishTime(publishNow ? now : null);
        announcementMapper.insert(row);

        if (publishNow) {
            writeLog(admin.userId(), "ANNOUNCE_PUBLISH", row.getId(), "发布公告：" + title);
        }
        return detail(row.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AnnouncementVo update(Long id, UpdateAnnouncementRequest request) {
        AuthUser admin = requireAdmin("仅管理员可以编辑公告");
        Announcement row = lockAnnouncement(id);
        if (STATUS_PUBLISHED.equals(row.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "已发布公告需先下架再编辑");
        }
        String title = requireText(request.getTitle(), "请填写公告标题", 128);
        String content = requireText(request.getContent(), "请填写公告正文", 2000);

        Announcement update = new Announcement();
        update.setId(id);
        update.setTitle(title);
        update.setContent(content);
        announcementMapper.updateById(update);
        return detail(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AnnouncementVo publish(Long id) {
        AuthUser admin = requireAdmin("仅管理员可以发布公告");
        Announcement row = lockAnnouncement(id);
        if (STATUS_PUBLISHED.equals(row.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "公告已经发布");
        }
        LocalDateTime now = systemMapper.selectNow();
        int rows = announcementMapper.publish(id, now);
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "公告状态已变化，请刷新后重试");
        }
        writeLog(admin.userId(), "ANNOUNCE_PUBLISH", id, "发布公告：" + row.getTitle());
        return detail(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AnnouncementVo withdraw(Long id) {
        AuthUser admin = requireAdmin("仅管理员可以下架公告");
        Announcement row = lockAnnouncement(id);
        if (!STATUS_PUBLISHED.equals(row.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "只有已发布公告可以下架");
        }
        int rows = announcementMapper.withdraw(id);
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "公告状态已变化，请刷新后重试");
        }
        writeLog(admin.userId(), "ANNOUNCE_WITHDRAW", id, "下架公告：" + row.getTitle());
        return detail(id);
    }

    private Announcement lockAnnouncement(Long id) {
        Announcement row = announcementMapper.selectByIdForUpdate(id);
        if (row == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "公告不存在");
        }
        return row;
    }

    private void decorate(List<AnnouncementVo> rows) {
        rows.forEach(row -> row.setStatusText(STATUS_TEXTS.getOrDefault(row.getStatus(), row.getStatus())));
    }

    private String normalizeStatus(String status) {
        String value = trimToNull(status);
        if (value == null) {
            return null;
        }
        String upper = value.toUpperCase();
        if (!STATUSES.contains(upper)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "公告状态筛选不合法");
        }
        return upper;
    }

    private String requireText(String value, String emptyMessage, int maxLength) {
        String text = value == null ? "" : value.trim();
        if (text.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, emptyMessage);
        }
        if (text.length() > maxLength) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "内容超过最大长度 " + maxLength);
        }
        return text;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private void writeLog(Long operatorId, String action, Long announcementId, String detail) {
        OperationLog log = new OperationLog();
        log.setOperatorId(operatorId);
        log.setAction(action);
        log.setBizType(BIZ_ANNOUNCEMENT);
        log.setBizId(announcementId);
        log.setDetail(detail != null && detail.length() > 500 ? detail.substring(0, 500) : detail);
        operationLogMapper.insert(log);
    }

    private boolean isAdmin(AuthUser user) {
        return "ADMIN".equals(user.roleCode());
    }

    private AuthUser requireLogin() {
        AuthUser user = LoginUserContext.get();
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "未登录");
        }
        return user;
    }

    private AuthUser requireAdmin(String message) {
        AuthUser user = requireLogin();
        if (!isAdmin(user)) {
            throw new BusinessException(ResultCode.FORBIDDEN, message);
        }
        return user;
    }
}
