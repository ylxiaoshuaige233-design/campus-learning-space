package com.campus.learning.space.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.learning.space.common.AuthUser;
import com.campus.learning.space.common.LoginUserContext;
import com.campus.learning.space.common.ResultCode;
import com.campus.learning.space.dto.CreateCreditActionRequest;
import com.campus.learning.space.dto.ReviewCreditAppealRequest;
import com.campus.learning.space.dto.SubmitCreditAppealRequest;
import com.campus.learning.space.entity.CreditAction;
import com.campus.learning.space.entity.CreditAppeal;
import com.campus.learning.space.entity.CreditEvent;
import com.campus.learning.space.entity.OperationLog;
import com.campus.learning.space.entity.SysConfig;
import com.campus.learning.space.entity.SysUser;
import com.campus.learning.space.exception.BusinessException;
import com.campus.learning.space.mapper.CreditActionMapper;
import com.campus.learning.space.mapper.CreditAppealMapper;
import com.campus.learning.space.mapper.CreditEventMapper;
import com.campus.learning.space.mapper.CreditQueryMapper;
import com.campus.learning.space.mapper.OperationLogMapper;
import com.campus.learning.space.mapper.SysConfigMapper;
import com.campus.learning.space.mapper.SysUserMapper;
import com.campus.learning.space.mapper.SystemMapper;
import com.campus.learning.space.service.CreditService;
import com.campus.learning.space.vo.CreditActionVo;
import com.campus.learning.space.vo.CreditAppealVo;
import com.campus.learning.space.vo.CreditEventVo;
import com.campus.learning.space.vo.CreditSourceVo;
import com.campus.learning.space.vo.CreditSummaryVo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 信用管理实现。
 *
 * 关键约束：
 * 1. 不写入 credit_event，只消费座位预约 V2 已经产生的事件；
 * 2. 一个事件只能有一条处置（uk_action_event）、一条申诉（uk_appeal_event）；
 * 3. 申诉通过时在同一事务内把处置改为 REVOKED；
 * 4. 扣分只从 sys_config 读取，未配置时 score_delta 为 NULL；
 * 5. 处置与申诉审核均使用行锁 + 条件更新。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CreditServiceImpl implements CreditService {

    private static final String ACTION_VALID = "VALID";
    private static final String ACTION_REVOKED = "REVOKED";
    private static final String APPEAL_PENDING = "PENDING";
    private static final String APPEAL_APPROVED = "APPROVED";
    private static final String APPEAL_REJECTED = "REJECTED";

    private static final String EVENT_NO_SHOW = "SEAT_NO_SHOW";
    private static final String EVENT_LEAVE_TIMEOUT = "TEMP_LEAVE_TIMEOUT";
    private static final String EVENT_EQUIPMENT_OVERDUE = "EQUIPMENT_OVERDUE";
    private static final String SOURCE_SEAT = "SEAT_RESERVATION";
    private static final String SOURCE_EQUIPMENT = "EQUIPMENT_BORROW";

    private static final Set<String> EVENT_TYPES = Set.of(
            EVENT_NO_SHOW, EVENT_LEAVE_TIMEOUT, EVENT_EQUIPMENT_OVERDUE);
    private static final Set<String> ACTION_STATUS_FILTERS = Set.of("NONE", ACTION_VALID, ACTION_REVOKED);
    private static final Set<String> APPEAL_STATUSES = Set.of(APPEAL_PENDING, APPEAL_APPROVED, APPEAL_REJECTED);
    private static final Set<String> APPEAL_STATUS_FILTERS = Set.of(
            "NONE", APPEAL_PENDING, APPEAL_APPROVED, APPEAL_REJECTED);

    private static final Map<String, String> EVENT_TEXTS = Map.of(
            EVENT_NO_SHOW, "座位爽约",
            EVENT_LEAVE_TIMEOUT, "暂离超时",
            EVENT_EQUIPMENT_OVERDUE, "设备逾期");
    private static final Map<String, String> SOURCE_TEXTS = Map.of(
            SOURCE_SEAT, "座位预约",
            SOURCE_EQUIPMENT, "设备借用");
    private static final Map<String, String> ACTION_TEXTS = Map.of(
            ACTION_VALID, "有效",
            ACTION_REVOKED, "已撤销");
    private static final Map<String, String> APPEAL_TEXTS = Map.of(
            APPEAL_PENDING, "待处理",
            APPEAL_APPROVED, "已通过",
            APPEAL_REJECTED, "已驳回");

    private static final String CONFIG_INITIAL_SCORE = "credit_initial_score";
    private static final String CONFIG_DEDUCT_NO_SHOW = "credit_deduct_no_show";
    private static final String CONFIG_DEDUCT_LEAVE_TIMEOUT = "credit_deduct_leave_timeout";
    private static final String CONFIG_DEDUCT_EQUIPMENT_OVERDUE = "credit_deduct_equipment_overdue";

    private static final String BIZ_EVENT = "CREDIT_EVENT";
    private static final String BIZ_APPEAL = "CREDIT_APPEAL";

    private final CreditEventMapper creditEventMapper;
    private final CreditActionMapper creditActionMapper;
    private final CreditAppealMapper creditAppealMapper;
    private final CreditQueryMapper creditQueryMapper;
    private final OperationLogMapper operationLogMapper;
    private final SysConfigMapper sysConfigMapper;
    private final SysUserMapper sysUserMapper;
    private final SystemMapper systemMapper;

    @Override
    public CreditSummaryVo summary() {
        AuthUser user = requireOwner("仅学生和教师可以查看本人信用");
        LocalDateTime now = systemMapper.selectNow();

        Integer initial = readInitialScore();
        List<CreditAction> validActions = creditQueryMapper.selectValidActionsByUser(user.userId());
        int validDelta = validActions.stream()
                .map(CreditAction::getScoreDelta)
                .filter(value -> value != null)
                .mapToInt(Integer::intValue)
                .sum();
        LocalDateTime restrictUntil = validActions.stream()
                .map(CreditAction::getRestrictUntil)
                .filter(value -> value != null && value.isAfter(now))
                .max(LocalDateTime::compareTo)
                .orElse(null);
        Long eventCount = creditEventMapper.selectCount(Wrappers.<CreditEvent>lambdaQuery()
                .eq(CreditEvent::getUserId, user.userId()));
        long pending = creditQueryMapper.countPendingAppealsByUser(user.userId());

        CreditSummaryVo vo = new CreditSummaryVo();
        vo.setInitialScore(initial);
        vo.setValidDelta(validDelta);
        vo.setScoreEnabled(initial != null);
        vo.setCurrentScore(initial == null ? null : initial + validDelta);
        vo.setEventCount(eventCount == null ? 0 : eventCount.intValue());
        vo.setValidActionCount(validActions.size());
        vo.setPendingAppealCount((int) pending);
        vo.setRestrictUntil(restrictUntil);
        return vo;
    }

    @Override
    public List<CreditEventVo> myEvents(String eventType) {
        AuthUser user = requireOwner("仅学生和教师可以查看本人信用");
        String type = validateEventType(eventType);
        List<CreditEventVo> events = creditQueryMapper.selectMyEvents(user.userId(), type);
        decorateEvents(events, true);
        return events;
    }

    @Override
    public CreditEventVo eventDetail(Long id) {
        AuthUser user = requireLogin();
        CreditEventVo vo = creditQueryMapper.selectEventDetail(id);
        if (vo == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "信用事件不存在");
        }
        boolean admin = "ADMIN".equals(user.roleCode());
        if (!admin && !user.userId().equals(vo.getUserId())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "信用事件不存在");
        }
        List<CreditEventVo> list = new ArrayList<>();
        list.add(vo);
        decorateEvents(list, !admin);
        attachSourceDetail(vo);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CreditAppealVo submitAppeal(Long eventId, SubmitCreditAppealRequest request) {
        AuthUser user = requireOwner("仅学生和教师可以提交信用申诉");
        String reason = trimToNull(request.getReason());
        if (reason == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "申诉说明不能为空");
        }

        CreditEvent event = creditQueryMapper.selectEventForUpdate(eventId);
        if (event == null || !user.userId().equals(event.getUserId())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "信用事件不存在");
        }

        CreditAction action = creditActionMapper.selectByEventIdForUpdate(eventId);
        if (action == null || !ACTION_VALID.equals(action.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "该事件尚未形成有效处置，不能申诉");
        }

        Long existing = creditAppealMapper.selectCount(Wrappers.<CreditAppeal>lambdaQuery()
                .eq(CreditAppeal::getEventId, eventId));
        if (existing != null && existing > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "该事件已提交过申诉，不能重复申诉");
        }

        CreditAppeal appeal = new CreditAppeal();
        appeal.setEventId(eventId);
        appeal.setStudentId(user.userId());
        appeal.setReason(reason);
        appeal.setStatus(APPEAL_PENDING);
        try {
            creditAppealMapper.insert(appeal);
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(ResultCode.CONFLICT, "该事件已提交过申诉，不能重复申诉");
        }

        writeLog(user.userId(), "CREDIT_APPEAL_SUBMIT", BIZ_APPEAL, appeal.getId(),
                "提交信用申诉，事件 #" + eventId + "：" + reason);
        return appealDetail(appeal.getId());
    }

    @Override
    public List<CreditEventVo> adminEvents(String keyword, String eventType,
                                           String actionStatus, String appealStatus,
                                           String startDate, String endDate) {
        requireAdmin("仅管理员可以查看全部信用事件");
        String type = validateEventType(eventType);
        String actionFilter = validateActionStatus(actionStatus);
        String appealFilter = validateAppealStatus(appealStatus);
        String start = validateDate(startDate, "开始日期");
        String end = validateDate(endDate, "结束日期");
        if (start != null && end != null && start.compareTo(end) > 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "开始日期不能晚于结束日期");
        }

        List<CreditEventVo> events = creditQueryMapper.selectEventsForAdmin(
                trimToNull(keyword), type, actionFilter, appealFilter, start, end);
        decorateEvents(events, false);
        return events;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CreditEventVo createAction(Long eventId, CreateCreditActionRequest request) {
        AuthUser admin = requireAdmin("仅管理员可以进行信用处置");

        CreditEvent event = creditQueryMapper.selectEventForUpdate(eventId);
        if (event == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "信用事件不存在");
        }
        Long existing = creditActionMapper.selectCount(Wrappers.<CreditAction>lambdaQuery()
                .eq(CreditAction::getEventId, eventId));
        if (existing != null && existing > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "该事件已处置，不能重复处置");
        }

        LocalDateTime now = systemMapper.selectNow();
        Integer scoreDelta = deductScoreFor(event.getEventType());
        LocalDateTime restrictUntil = request.getRestrictUntil();
        if (restrictUntil != null && !restrictUntil.isAfter(now)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "限制截止时间必须晚于当前时间");
        }
        if (scoreDelta == null && restrictUntil == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST,
                    "扣分未配置时必须设置限制截止时间，否则处置无实际作用");
        }

        CreditAction action = new CreditAction();
        action.setEventId(eventId);
        action.setScoreDelta(scoreDelta);
        action.setRestrictUntil(restrictUntil);
        action.setStatus(ACTION_VALID);
        try {
            creditActionMapper.insert(action);
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(ResultCode.CONFLICT, "该事件已处置，不能重复处置");
        }

        String remark = trimToNull(request.getRemark());
        String detail = "信用处置，事件 " + event.getEventType()
                + "，扣分 " + (scoreDelta == null ? "未配置" : String.valueOf(scoreDelta))
                + "，限制截止 " + (restrictUntil == null ? "未设置" : restrictUntil.toString())
                + (remark == null ? "" : "，备注：" + remark);
        writeLog(admin.userId(), "CREDIT_ACTION_CREATE", BIZ_EVENT, eventId, detail);

        CreditEventVo vo = creditQueryMapper.selectEventDetail(eventId);
        List<CreditEventVo> list = new ArrayList<>();
        list.add(vo);
        decorateEvents(list, false);
        attachSourceDetail(vo);
        return vo;
    }

    @Override
    public List<CreditAppealVo> adminAppeals(String status, String keyword) {
        requireAdmin("仅管理员可以查看申诉");
        String statusFilter = trimToNull(status);
        if (statusFilter != null && !APPEAL_STATUSES.contains(statusFilter)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "不支持的申诉状态: " + statusFilter);
        }
        List<CreditAppealVo> appeals = creditQueryMapper.selectAppeals(
                statusFilter, trimToNull(keyword));
        appeals.forEach(this::decorateAppeal);
        return appeals;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CreditAppealVo reviewAppeal(Long appealId, ReviewCreditAppealRequest request) {
        AuthUser admin = requireAdmin("仅管理员可以审核申诉");
        CreditAppeal appeal = creditAppealMapper.selectByIdForUpdate(appealId);
        if (appeal == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "申诉不存在");
        }
        if (!APPEAL_PENDING.equals(appeal.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "该申诉已处理，不能重复审核");
        }

        LocalDateTime now = systemMapper.selectNow();
        String remark = trimToNull(request.getRemark());

        if (Boolean.TRUE.equals(request.getApproved())) {
            CreditAction action = creditActionMapper.selectByEventIdForUpdate(appeal.getEventId());
            if (action == null || !ACTION_VALID.equals(action.getStatus())) {
                throw new BusinessException(ResultCode.CONFLICT, "关联处置不存在或已撤销，无法通过申诉");
            }
            int actionUpdated = creditActionMapper.update(null, Wrappers.<CreditAction>lambdaUpdate()
                    .eq(CreditAction::getId, action.getId())
                    .eq(CreditAction::getStatus, ACTION_VALID)
                    .set(CreditAction::getStatus, ACTION_REVOKED)
                    .set(CreditAction::getRevokedByAppealId, appealId)
                    .set(CreditAction::getRevokeTime, now));
            if (actionUpdated == 0) {
                throw new BusinessException(ResultCode.CONFLICT, "关联处置状态已变化，请刷新后重试");
            }
            int appealUpdated = creditAppealMapper.update(null, Wrappers.<CreditAppeal>lambdaUpdate()
                    .eq(CreditAppeal::getId, appealId)
                    .eq(CreditAppeal::getStatus, APPEAL_PENDING)
                    .set(CreditAppeal::getStatus, APPEAL_APPROVED)
                    .set(CreditAppeal::getHandlerId, admin.userId())
                    .set(CreditAppeal::getHandleTime, now)
                    .set(CreditAppeal::getHandleRemark, remark));
            if (appealUpdated == 0) {
                throw new BusinessException(ResultCode.CONFLICT, "申诉状态已变化，请刷新后重试");
            }
            writeLog(admin.userId(), "CREDIT_APPEAL_APPROVE", BIZ_APPEAL, appealId,
                    "申诉通过，撤销事件处置 #" + appeal.getEventId()
                            + (remark == null ? "" : "，备注：" + remark));
        } else {
            int appealUpdated = creditAppealMapper.update(null, Wrappers.<CreditAppeal>lambdaUpdate()
                    .eq(CreditAppeal::getId, appealId)
                    .eq(CreditAppeal::getStatus, APPEAL_PENDING)
                    .set(CreditAppeal::getStatus, APPEAL_REJECTED)
                    .set(CreditAppeal::getHandlerId, admin.userId())
                    .set(CreditAppeal::getHandleTime, now)
                    .set(CreditAppeal::getHandleRemark, remark));
            if (appealUpdated == 0) {
                throw new BusinessException(ResultCode.CONFLICT, "申诉状态已变化，请刷新后重试");
            }
            writeLog(admin.userId(), "CREDIT_APPEAL_REJECT", BIZ_APPEAL, appealId,
                    "申诉驳回" + (remark == null ? "" : "：" + remark));
        }

        return appealDetail(appealId);
    }

    // ---------------- 内部方法 ----------------

    private CreditAppealVo appealDetail(Long appealId) {
        CreditAppealVo vo = creditQueryMapper.selectAppealById(appealId);
        if (vo == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "申诉不存在");
        }
        decorateAppeal(vo);
        return vo;
    }

    private void decorateEvents(List<CreditEventVo> events, boolean owner) {
        if (events == null || events.isEmpty()) {
            return;
        }
        List<Long> eventIds = events.stream().map(CreditEventVo::getId).toList();

        List<CreditAction> actions = creditActionMapper.selectList(Wrappers.<CreditAction>lambdaQuery()
                .in(CreditAction::getEventId, eventIds));
        Map<Long, CreditAction> actionMap = new HashMap<>();
        actions.forEach(item -> actionMap.put(item.getEventId(), item));

        List<CreditAppeal> appeals = creditAppealMapper.selectList(Wrappers.<CreditAppeal>lambdaQuery()
                .in(CreditAppeal::getEventId, eventIds));
        Map<Long, CreditAppeal> appealMap = new HashMap<>();
        appeals.forEach(item -> appealMap.put(item.getEventId(), item));

        Set<Long> handlerIds = new HashSet<>();
        appeals.stream()
                .map(CreditAppeal::getHandlerId)
                .filter(id -> id != null)
                .forEach(handlerIds::add);
        Map<Long, String> handlerNames = new HashMap<>();
        if (!handlerIds.isEmpty()) {
            sysUserMapper.selectBatchIds(handlerIds)
                    .forEach(item -> handlerNames.put(item.getId(), item.getRealName()));
        }

        for (CreditEventVo vo : events) {
            vo.setEventTypeText(EVENT_TEXTS.getOrDefault(vo.getEventType(), vo.getEventType()));
            vo.setSourceTypeText(SOURCE_TEXTS.getOrDefault(vo.getSourceType(), vo.getSourceType()));
            Integer deduct = deductScoreFor(vo.getEventType());
            vo.setDeductScore(deduct);
            vo.setDeductConfigured(deduct != null);

            CreditAction action = actionMap.get(vo.getId());
            if (action != null) {
                vo.setAction(toActionVo(action));
            }
            CreditAppeal appeal = appealMap.get(vo.getId());
            if (appeal != null) {
                vo.setAppeal(toAppealVo(appeal, handlerNames.get(appeal.getHandlerId()),
                        vo.getEventType(), vo.getOccurTime()));
            }
            boolean canAppeal = owner && action != null
                    && ACTION_VALID.equals(action.getStatus()) && appeal == null;
            vo.setCanAppeal(canAppeal);
        }
    }

    private void attachSourceDetail(CreditEventVo vo) {
        if (vo == null || vo.getSourceId() == null) {
            return;
        }
        CreditSourceVo source = null;
        if (SOURCE_SEAT.equals(vo.getSourceType())) {
            source = creditQueryMapper.selectSeatSource(vo.getSourceId());
        } else if (SOURCE_EQUIPMENT.equals(vo.getSourceType())) {
            source = creditQueryMapper.selectEquipmentSource(vo.getSourceId());
        }
        vo.setSourceDetail(source);
    }

    private void decorateAppeal(CreditAppealVo vo) {
        vo.setEventTypeText(EVENT_TEXTS.getOrDefault(vo.getEventType(), vo.getEventType()));
        vo.setStatusText(APPEAL_TEXTS.getOrDefault(vo.getStatus(), vo.getStatus()));
        if (vo.getActionStatus() != null) {
            vo.setActionStatusText(ACTION_TEXTS.getOrDefault(vo.getActionStatus(), vo.getActionStatus()));
        }
    }

    private CreditActionVo toActionVo(CreditAction action) {
        CreditActionVo vo = new CreditActionVo();
        vo.setId(action.getId());
        vo.setScoreDelta(action.getScoreDelta());
        vo.setScoreConfigured(action.getScoreDelta() != null);
        vo.setRestrictUntil(action.getRestrictUntil());
        vo.setStatus(action.getStatus());
        vo.setStatusText(ACTION_TEXTS.getOrDefault(action.getStatus(), action.getStatus()));
        vo.setRevokedByAppealId(action.getRevokedByAppealId());
        vo.setRevokeTime(action.getRevokeTime());
        return vo;
    }

    private CreditAppealVo toAppealVo(CreditAppeal appeal, String handlerName,
                                      String eventType, LocalDateTime occurTime) {
        CreditAppealVo vo = new CreditAppealVo();
        vo.setId(appeal.getId());
        vo.setEventId(appeal.getEventId());
        vo.setStudentId(appeal.getStudentId());
        vo.setEventType(eventType);
        vo.setEventTypeText(EVENT_TEXTS.getOrDefault(eventType, eventType));
        vo.setOccurTime(occurTime);
        vo.setReason(appeal.getReason());
        vo.setStatus(appeal.getStatus());
        vo.setStatusText(APPEAL_TEXTS.getOrDefault(appeal.getStatus(), appeal.getStatus()));
        vo.setCreatedAt(appeal.getCreatedAt());
        vo.setHandlerId(appeal.getHandlerId());
        vo.setHandlerName(handlerName);
        vo.setHandleTime(appeal.getHandleTime());
        vo.setHandleRemark(appeal.getHandleRemark());
        return vo;
    }

    private String validateEventType(String eventType) {
        String value = trimToNull(eventType);
        if (value != null && !EVENT_TYPES.contains(value)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "不支持的事件类型: " + value);
        }
        return value;
    }

    private String validateActionStatus(String actionStatus) {
        String value = trimToNull(actionStatus);
        if (value != null && !ACTION_STATUS_FILTERS.contains(value)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "不支持的处置状态: " + value);
        }
        return value;
    }

    private String validateAppealStatus(String appealStatus) {
        String value = trimToNull(appealStatus);
        if (value != null && !APPEAL_STATUS_FILTERS.contains(value)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "不支持的申诉状态: " + value);
        }
        return value;
    }

    private String validateDate(String value, String label) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            return null;
        }
        try {
            LocalDate.parse(trimmed);
            return trimmed;
        } catch (DateTimeParseException ex) {
            throw new BusinessException(ResultCode.BAD_REQUEST, label + "格式应为 yyyy-MM-dd");
        }
    }

    private Integer readInitialScore() {
        return readConfigInt(CONFIG_INITIAL_SCORE, true);
    }

    private Integer deductScoreFor(String eventType) {
        String key = switch (eventType == null ? "" : eventType) {
            case EVENT_NO_SHOW -> CONFIG_DEDUCT_NO_SHOW;
            case EVENT_LEAVE_TIMEOUT -> CONFIG_DEDUCT_LEAVE_TIMEOUT;
            case EVENT_EQUIPMENT_OVERDUE -> CONFIG_DEDUCT_EQUIPMENT_OVERDUE;
            default -> null;
        };
        return key == null ? null : readConfigInt(key, false);
    }

    /**
     * 读取整数配置。initial 要求为正数，扣分要求为负数；
     * 空值、非整数或符号不符都视为未配置，返回 null。
     */
    private Integer readConfigInt(String key, boolean positive) {
        SysConfig config = sysConfigMapper.selectById(key);
        if (config == null || config.getConfigValue() == null) {
            return null;
        }
        String text = config.getConfigValue().trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            int value = Integer.parseInt(text);
            if (positive ? value > 0 : value < 0) {
                return value;
            }
            return null;
        } catch (NumberFormatException ex) {
            log.warn("信用配置不是合法整数，按未配置处理: key={}, value={}", key, text);
            return null;
        }
    }

    private void writeLog(Long operatorId, String action, String bizType, Long bizId, String detail) {
        OperationLog logRow = new OperationLog();
        logRow.setOperatorId(operatorId);
        logRow.setAction(action);
        logRow.setBizType(bizType);
        logRow.setBizId(bizId);
        logRow.setDetail(detail != null && detail.length() > 500
                ? detail.substring(0, 500) : detail);
        operationLogMapper.insert(logRow);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private AuthUser requireLogin() {
        AuthUser authUser = LoginUserContext.get();
        if (authUser == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "未登录");
        }
        return authUser;
    }

    private AuthUser requireOwner(String message) {
        AuthUser authUser = requireLogin();
        if (!"STUDENT".equals(authUser.roleCode()) && !"TEACHER".equals(authUser.roleCode())) {
            throw new BusinessException(ResultCode.FORBIDDEN, message);
        }
        return authUser;
    }

    private AuthUser requireAdmin(String message) {
        AuthUser authUser = requireLogin();
        if (!"ADMIN".equals(authUser.roleCode())) {
            throw new BusinessException(ResultCode.FORBIDDEN, message);
        }
        return authUser;
    }
}
