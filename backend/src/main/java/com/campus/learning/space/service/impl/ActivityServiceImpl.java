package com.campus.learning.space.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.learning.space.common.AuthUser;
import com.campus.learning.space.common.LoginUserContext;
import com.campus.learning.space.common.ResultCode;
import com.campus.learning.space.common.SeatTimeSlots;
import com.campus.learning.space.dto.CreateActivityRequest;
import com.campus.learning.space.dto.CreateActivitySignTaskRequest;
import com.campus.learning.space.dto.ReviewActivityEnrollmentRequest;
import com.campus.learning.space.dto.SubmitActivityFeedbackRequest;
import com.campus.learning.space.entity.Activity;
import com.campus.learning.space.entity.ActivityEnrollment;
import com.campus.learning.space.entity.ActivityFeedback;
import com.campus.learning.space.entity.ActivitySignRecord;
import com.campus.learning.space.entity.ActivitySignTask;
import com.campus.learning.space.entity.Building;
import com.campus.learning.space.entity.OperationLog;
import com.campus.learning.space.entity.Room;
import com.campus.learning.space.entity.RoomOccupation;
import com.campus.learning.space.exception.BusinessException;
import com.campus.learning.space.mapper.ActivityEnrollmentMapper;
import com.campus.learning.space.mapper.ActivityFeedbackMapper;
import com.campus.learning.space.mapper.ActivityMapper;
import com.campus.learning.space.mapper.ActivitySignRecordMapper;
import com.campus.learning.space.mapper.ActivitySignTaskMapper;
import com.campus.learning.space.mapper.BuildingMapper;
import com.campus.learning.space.mapper.OperationLogMapper;
import com.campus.learning.space.mapper.RoomMapper;
import com.campus.learning.space.mapper.RoomOccupationMapper;
import com.campus.learning.space.mapper.SystemMapper;
import com.campus.learning.space.service.ActivityService;
import com.campus.learning.space.service.SeatRuleService;
import com.campus.learning.space.vo.ActivityEnrollmentVo;
import com.campus.learning.space.vo.ActivityManageVo;
import com.campus.learning.space.vo.ActivitySignTaskVo;
import com.campus.learning.space.vo.ActivityVo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 学习活动实现。
 *
 * 发布活动时在事务内写 activity 与 room_occupation；
 * 报名审核先锁定 activity 行再统计 APPROVED 人数，避免并发超额。
 * 活动签到只写 activity_sign_record，与课堂签到表完全隔离。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ActivityServiceImpl implements ActivityService {

    private static final String STATUS_PUBLISHED = "PUBLISHED";
    private static final String STATUS_CANCELLED = "CANCELLED";
    private static final String STATUS_FINISHED = "FINISHED";

    private static final String ENROLL_PENDING = "PENDING";
    private static final String ENROLL_APPROVED = "APPROVED";
    private static final String ENROLL_REJECTED = "REJECTED";
    private static final String ENROLL_CANCELLED = "CANCELLED";

    private static final String TASK_READY = "READY";
    private static final String TASK_OPEN = "OPEN";
    private static final String TASK_CLOSED = "CLOSED";

    private static final Set<String> ACTIVITY_STATUSES = Set.of(
            STATUS_PUBLISHED, STATUS_CANCELLED, STATUS_FINISHED);
    private static final Map<String, String> STATUS_TEXTS = Map.of(
            STATUS_PUBLISHED, "已发布",
            STATUS_CANCELLED, "已取消",
            STATUS_FINISHED, "已结束");
    private static final Map<String, String> TYPE_TEXTS = Map.of(
            "READING", "读书会",
            "LECTURE", "辅导讲座",
            "EXCHANGE", "学习交流");
    private static final Map<String, String> ENROLL_TEXTS = Map.of(
            ENROLL_PENDING, "待审核",
            ENROLL_APPROVED, "已通过",
            ENROLL_REJECTED, "已驳回",
            ENROLL_CANCELLED, "已取消");
    private static final Map<String, String> TASK_TEXTS = Map.of(
            TASK_READY, "未开始",
            TASK_OPEN, "进行中",
            TASK_CLOSED, "已结束");

    private static final Set<String> ROOM_TYPES = Set.of("SEMINAR", "CLASSROOM");
    private static final String ROOM_OPEN = "OPEN";
    private static final String BUILDING_ENABLED = "ENABLED";
    private static final String SOURCE_TYPE_ACTIVITY = "ACTIVITY";
    private static final String BIZ_TYPE = "ACTIVITY";

    private static final LocalTime OPEN_TIME = LocalTime.of(8, 0);
    private static final LocalTime CLOSE_TIME = LocalTime.of(22, 0);
    private static final int MAX_MINUTES = 240;
    private static final int ADVANCE_DAYS = 30;
    private static final int SIGN_EARLY_MINUTES = 30;

    private final ActivityMapper activityMapper;
    private final ActivityEnrollmentMapper enrollmentMapper;
    private final ActivitySignTaskMapper signTaskMapper;
    private final ActivitySignRecordMapper signRecordMapper;
    private final ActivityFeedbackMapper feedbackMapper;
    private final RoomMapper roomMapper;
    private final BuildingMapper buildingMapper;
    private final RoomOccupationMapper roomOccupationMapper;
    private final OperationLogMapper operationLogMapper;
    private final SeatRuleService seatRuleService;
    private final SystemMapper systemMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ActivityVo publish(CreateActivityRequest request) {
        AuthUser teacher = requireTeacher("仅教师可以发布学习活动");
        String activityType = validateActivityType(request.getActivityType());

        Room room = roomMapper.selectById(request.getRoomId());
        if (room == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "房间不存在");
        }
        Building building = buildingMapper.selectById(room.getBuildingId());
        if (building == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "楼栋不存在");
        }
        if (!ROOM_TYPES.contains(room.getRoomType())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "只能在研讨室或教室发布活动");
        }
        if (!ROOM_OPEN.equals(room.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "该房间当前未开放");
        }
        if (!BUILDING_ENABLED.equals(building.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "该楼栋当前未开放");
        }
        if (request.getCapacity() > room.getCapacity()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "人数上限超过房间容量");
        }

        LocalDateTime dbNow = systemMapper.selectNow();
        List<Integer> slots = validateActivityTime(request, dbNow, slotMinutes());

        if (hasOccupationConflict(room.getId(), request.getStartTime().toLocalDate(), slots)) {
            throw new BusinessException(ResultCode.CONFLICT, "该时段已被占用");
        }

        Activity activity = new Activity();
        activity.setTitle(request.getTitle().trim());
        activity.setActivityType(activityType);
        activity.setOrganizerId(teacher.userId());
        activity.setRoomId(room.getId());
        activity.setStartTime(request.getStartTime());
        activity.setEndTime(request.getEndTime());
        activity.setCapacity(request.getCapacity());
        activity.setEnrollDeadline(request.getEnrollDeadline());
        activity.setJoinCondition(trimToNull(request.getJoinCondition()));
        activity.setDescription(trimToNull(request.getDescription()));
        activity.setStatus(STATUS_PUBLISHED);
        activity.setLockVersion(0);
        activity.setCreatedAt(dbNow);
        activityMapper.insert(activity);

        try {
            for (Integer slotIndex : slots) {
                RoomOccupation occupation = new RoomOccupation();
                occupation.setRoomId(room.getId());
                occupation.setOccupyDate(activity.getStartTime().toLocalDate());
                occupation.setSlotIndex(slotIndex);
                occupation.setSourceType(SOURCE_TYPE_ACTIVITY);
                occupation.setSourceId(activity.getId());
                roomOccupationMapper.insert(occupation);
            }
        } catch (DuplicateKeyException ex) {
            log.info("活动发布占用冲突: activityId={}, roomId={}, slots={}",
                    activity.getId(), room.getId(), slots);
            throw new BusinessException(ResultCode.CONFLICT, "该时段已被占用");
        }

        writeLog(teacher.userId(), "ACTIVITY_PUBLISH", activity.getId(),
                "发布活动：" + activity.getTitle());
        log.info("活动已发布: id={}, organizerId={}, roomId={}, {}~{}",
                activity.getId(), teacher.userId(), room.getId(),
                activity.getStartTime(), activity.getEndTime());
        return detailForTeacher(activity.getId(), dbNow);
    }

    @Override
    public List<ActivityVo> listMine(String status) {
        requireTeacher("仅教师可以查看活动管理");
        validateActivityStatus(status);
        LocalDateTime dbNow = systemMapper.selectNow();
        return activityMapper.selectMine(currentUserId(), status)
                .stream().map(vo -> fill(vo, dbNow)).toList();
    }

    @Override
    public ActivityManageVo manage(Long id) {
        requireTeacher("仅教师可以查看活动管理");
        requireOwnedActivity(id);
        LocalDateTime dbNow = systemMapper.selectNow();

        ActivityVo activityVo = activityMapper.selectActivityDetail(id, null);
        if (activityVo == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "活动不存在");
        }
        fill(activityVo, dbNow);

        List<ActivityEnrollmentVo> enrollments = enrollmentMapper.selectByActivity(id);
        enrollments.forEach(this::fillEnrollment);

        ActivitySignTask task = selectTask(id);
        ActivitySignTaskVo taskVo = task == null ? null
                : toTaskVo(task, signRecordMapper.countByActivity(id), dbNow);

        ActivityManageVo vo = new ActivityManageVo();
        vo.setActivity(activityVo);
        vo.setEnrollments(enrollments);
        vo.setSignTask(taskVo);
        vo.setFeedbacks(feedbackMapper.selectByActivity(id));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ActivityVo cancel(Long id) {
        AuthUser teacher = requireTeacher("仅教师可以取消活动");
        Activity activity = activityMapper.selectByIdForUpdate(id);
        if (activity == null || !teacher.userId().equals(activity.getOrganizerId())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "活动不存在");
        }
        LocalDateTime dbNow = systemMapper.selectNow();
        if (!STATUS_PUBLISHED.equals(activity.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "当前活动状态不能取消");
        }
        if (!dbNow.isBefore(activity.getStartTime())) {
            throw new BusinessException(ResultCode.CONFLICT, "活动已开始，不能取消");
        }

        int updated = activityMapper.update(null, Wrappers.<Activity>lambdaUpdate()
                .eq(Activity::getId, id)
                .eq(Activity::getStatus, STATUS_PUBLISHED)
                .set(Activity::getStatus, STATUS_CANCELLED));
        if (updated == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "活动状态已变化，请刷新");
        }

        roomOccupationMapper.delete(Wrappers.<RoomOccupation>lambdaQuery()
                .eq(RoomOccupation::getSourceType, SOURCE_TYPE_ACTIVITY)
                .eq(RoomOccupation::getSourceId, id));

        writeLog(teacher.userId(), "ACTIVITY_CANCEL", id, "取消活动：" + activity.getTitle());
        log.info("活动已取消: id={}, organizerId={}", id, teacher.userId());
        return detailForTeacher(id, dbNow);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ActivityManageVo reviewEnrollment(Long activityId, Long enrollmentId,
                                             ReviewActivityEnrollmentRequest request) {
        AuthUser teacher = requireTeacher("仅教师可以审核活动报名");
        Activity activity = activityMapper.selectByIdForUpdate(activityId);
        if (activity == null || !teacher.userId().equals(activity.getOrganizerId())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "活动不存在");
        }
        LocalDateTime dbNow = systemMapper.selectNow();
        if (!STATUS_PUBLISHED.equals(activity.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "活动当前不可审核报名");
        }
        if (!dbNow.isBefore(activity.getStartTime())) {
            throw new BusinessException(ResultCode.CONFLICT, "活动已开始，不能再审核报名");
        }

        ActivityEnrollment enrollment = enrollmentMapper.selectById(enrollmentId);
        if (enrollment == null || !activityId.equals(enrollment.getActivityId())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "报名记录不存在");
        }
        if (!ENROLL_PENDING.equals(enrollment.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "该报名已处理，请刷新");
        }

        String remark = trimToNull(request.getRemark());
        int updated;
        if (Boolean.TRUE.equals(request.getApproved())) {
            Long approved = enrollmentMapper.selectCount(Wrappers.<ActivityEnrollment>lambdaQuery()
                    .eq(ActivityEnrollment::getActivityId, activityId)
                    .eq(ActivityEnrollment::getStatus, ENROLL_APPROVED));
            if (approved != null && approved.intValue() >= activity.getCapacity()) {
                throw new BusinessException(ResultCode.CONFLICT, "名额已满，不能再通过报名");
            }
            updated = enrollmentMapper.update(null, Wrappers.<ActivityEnrollment>lambdaUpdate()
                    .eq(ActivityEnrollment::getId, enrollmentId)
                    .eq(ActivityEnrollment::getStatus, ENROLL_PENDING)
                    .set(ActivityEnrollment::getStatus, ENROLL_APPROVED)
                    .set(ActivityEnrollment::getReviewTime, dbNow)
                    .set(ActivityEnrollment::getReviewRemark, remark));
        } else {
            updated = enrollmentMapper.update(null, Wrappers.<ActivityEnrollment>lambdaUpdate()
                    .eq(ActivityEnrollment::getId, enrollmentId)
                    .eq(ActivityEnrollment::getStatus, ENROLL_PENDING)
                    .set(ActivityEnrollment::getStatus, ENROLL_REJECTED)
                    .set(ActivityEnrollment::getReviewTime, dbNow)
                    .set(ActivityEnrollment::getReviewRemark, remark));
        }
        if (updated == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "该报名已处理，请刷新");
        }

        log.info("活动报名审核完成: activityId={}, enrollmentId={}, approved={}, reviewerId={}",
                activityId, enrollmentId, request.getApproved(), teacher.userId());
        return manage(activityId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ActivitySignTaskVo createSignTask(Long activityId, CreateActivitySignTaskRequest request) {
        AuthUser teacher = requireTeacher("仅教师可以创建活动签到");
        Activity activity = activityMapper.selectById(activityId);
        if (activity == null || !teacher.userId().equals(activity.getOrganizerId())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "活动不存在");
        }
        LocalDateTime dbNow = systemMapper.selectNow();
        if (!STATUS_PUBLISHED.equals(activity.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "活动当前不可创建签到");
        }
        if (!dbNow.isBefore(activity.getEndTime())) {
            throw new BusinessException(ResultCode.CONFLICT, "活动已结束，不能创建签到");
        }
        if (selectTask(activityId) != null) {
            throw new BusinessException(ResultCode.CONFLICT, "该活动已创建签到任务");
        }

        LocalDateTime openTime = request.getOpenTime();
        LocalDateTime closeTime = request.getCloseTime();
        if (openTime.isBefore(activity.getStartTime().minusMinutes(SIGN_EARLY_MINUTES))) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "签到开始时间不能早于活动开始前 30 分钟");
        }
        if (closeTime.isAfter(activity.getEndTime())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "签到结束时间不能晚于活动结束时间");
        }
        if (!closeTime.isAfter(openTime)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "签到结束时间必须晚于开始时间");
        }
        if (!closeTime.isAfter(dbNow)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "签到结束时间必须晚于当前时间");
        }

        ActivitySignTask task = new ActivitySignTask();
        task.setActivityId(activityId);
        task.setOrganizerId(teacher.userId());
        task.setOpenTime(openTime);
        task.setCloseTime(closeTime);
        task.setStatus(dbNow.isBefore(openTime) ? TASK_READY : TASK_OPEN);
        try {
            signTaskMapper.insert(task);
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(ResultCode.CONFLICT, "该活动已创建签到任务");
        }
        log.info("活动签到任务已创建: activityId={}, taskId={}, {}~{}",
                activityId, task.getId(), openTime, closeTime);
        return toTaskVo(task, 0, dbNow);
    }

    @Override
    public List<ActivityVo> listForStudent(String activityType, String keyword) {
        AuthUser student = requireStudent("仅学生可以报名学习活动");
        String type = activityType == null || activityType.isBlank() ? null : validateActivityType(activityType);
        String key = keyword == null || keyword.isBlank() ? null : keyword.trim();
        LocalDateTime dbNow = systemMapper.selectNow();
        List<ActivityVo> list = activityMapper.selectStudentActivities(
                student.userId(), type, key, dbNow);
        list.forEach(vo -> {
            fill(vo, dbNow);
            vo.setCanEnroll(studentCanEnroll(vo, dbNow));
            vo.setCanCancelEnrollment(studentCanCancelEnrollment(vo, dbNow));
        });
        return list;
    }

    @Override
    public List<ActivityVo> listMyEnrollments() {
        AuthUser student = requireStudent("仅学生可以查看活动报名");
        LocalDateTime dbNow = systemMapper.selectNow();
        List<ActivityVo> list = activityMapper.selectMyEnrolledActivities(student.userId());
        list.forEach(vo -> {
            fill(vo, dbNow);
            vo.setCanCancelEnrollment(studentCanCancelEnrollment(vo, dbNow));
            vo.setCanEnroll(false);
        });
        return list;
    }

    @Override
    public ActivityVo studentDetail(Long id) {
        AuthUser student = requireStudent("仅学生可以查看学习活动");
        LocalDateTime dbNow = systemMapper.selectNow();
        ActivityVo vo = activityMapper.selectActivityDetail(id, student.userId());
        if (vo == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "活动不存在");
        }
        if (STATUS_CANCELLED.equals(vo.getStatus()) && vo.getMyEnrollmentStatus() == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "活动不存在");
        }
        fill(vo, dbNow);

        ActivityEnrollment enrollment = selectEnrollment(id, student.userId());
        if (enrollment != null) {
            vo.setMyEnrollmentId(enrollment.getId());
            vo.setMyEnrollmentStatus(enrollment.getStatus());
            vo.setMyEnrollmentRemark(enrollment.getReviewRemark());
        }

        ActivitySignTask task = selectTask(id);
        ActivitySignRecord signRecord = null;
        if (task != null) {
            vo.setSignTask(toTaskVo(task, signRecordMapper.countByActivity(id), dbNow));
            signRecord = signRecordMapper.selectOne(Wrappers.<ActivitySignRecord>lambdaQuery()
                    .eq(ActivitySignRecord::getSignTaskId, task.getId())
                    .eq(ActivitySignRecord::getStudentId, student.userId())
                    .last("LIMIT 1"));
        }
        ActivityFeedback feedback = selectFeedback(id, student.userId());

        boolean approved = enrollment != null && ENROLL_APPROVED.equals(enrollment.getStatus());
        boolean signed = signRecord != null;
        vo.setMySigned(signed);
        vo.setMyFeedbackContent(feedback == null ? null : feedback.getContent());
        vo.setCanEnroll(studentCanEnroll(vo, dbNow));
        vo.setCanCancelEnrollment(studentCanCancelEnrollment(vo, dbNow));
        vo.setCanSign(approved
                && STATUS_PUBLISHED.equals(vo.getStatus())
                && task != null
                && !dbNow.isBefore(task.getOpenTime())
                && dbNow.isBefore(task.getCloseTime())
                && !signed);
        vo.setCanFeedback(approved
                && !STATUS_CANCELLED.equals(vo.getStatus())
                && !dbNow.isBefore(vo.getEndTime())
                && feedback == null);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ActivityVo enroll(Long id) {
        AuthUser student = requireStudent("仅学生可以报名学习活动");
        Activity activity = activityMapper.selectByIdForUpdate(id);
        if (activity == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "活动不存在");
        }
        LocalDateTime dbNow = systemMapper.selectNow();
        if (!STATUS_PUBLISHED.equals(activity.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "活动当前不可报名");
        }
        if (!dbNow.isBefore(activity.getEnrollDeadline())) {
            throw new BusinessException(ResultCode.CONFLICT, "报名已截止");
        }
        if (!dbNow.isBefore(activity.getStartTime())) {
            throw new BusinessException(ResultCode.CONFLICT, "活动已开始");
        }
        Long approved = enrollmentMapper.selectCount(Wrappers.<ActivityEnrollment>lambdaQuery()
                .eq(ActivityEnrollment::getActivityId, id)
                .eq(ActivityEnrollment::getStatus, ENROLL_APPROVED));
        if (approved != null && approved.intValue() >= activity.getCapacity()) {
            throw new BusinessException(ResultCode.CONFLICT, "报名名额已满");
        }

        ActivityEnrollment existing = selectEnrollment(id, student.userId());
        if (existing != null) {
            if (ENROLL_PENDING.equals(existing.getStatus()) || ENROLL_APPROVED.equals(existing.getStatus())) {
                throw new BusinessException(ResultCode.CONFLICT, "已报名该活动");
            }
            int updated = enrollmentMapper.update(null, Wrappers.<ActivityEnrollment>lambdaUpdate()
                    .eq(ActivityEnrollment::getId, existing.getId())
                    .in(ActivityEnrollment::getStatus, ENROLL_CANCELLED, ENROLL_REJECTED)
                    .set(ActivityEnrollment::getStatus, ENROLL_PENDING)
                    .set(ActivityEnrollment::getApplyTime, dbNow)
                    .set(ActivityEnrollment::getReviewTime, null)
                    .set(ActivityEnrollment::getReviewRemark, null));
            if (updated == 0) {
                throw new BusinessException(ResultCode.CONFLICT, "报名状态已变化，请刷新");
            }
        } else {
            ActivityEnrollment enrollment = new ActivityEnrollment();
            enrollment.setActivityId(id);
            enrollment.setStudentId(student.userId());
            enrollment.setStatus(ENROLL_PENDING);
            enrollment.setApplyTime(dbNow);
            try {
                enrollmentMapper.insert(enrollment);
            } catch (DuplicateKeyException ex) {
                throw new BusinessException(ResultCode.CONFLICT, "已报名该活动");
            }
        }

        log.info("活动报名已提交: activityId={}, studentId={}", id, student.userId());
        return studentDetail(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ActivityVo cancelEnrollment(Long id) {
        AuthUser student = requireStudent("仅学生可以取消活动报名");
        Activity activity = activityMapper.selectByIdForUpdate(id);
        if (activity == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "活动不存在");
        }
        LocalDateTime dbNow = systemMapper.selectNow();
        if (!dbNow.isBefore(activity.getStartTime())) {
            throw new BusinessException(ResultCode.CONFLICT, "活动已开始，不能取消报名");
        }
        ActivityEnrollment enrollment = selectEnrollment(id, student.userId());
        if (enrollment == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "报名记录不存在");
        }
        if (!ENROLL_PENDING.equals(enrollment.getStatus()) && !ENROLL_APPROVED.equals(enrollment.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "当前报名状态不能取消");
        }

        int updated = enrollmentMapper.update(null, Wrappers.<ActivityEnrollment>lambdaUpdate()
                .eq(ActivityEnrollment::getId, enrollment.getId())
                .eq(ActivityEnrollment::getStudentId, student.userId())
                .in(ActivityEnrollment::getStatus, ENROLL_PENDING, ENROLL_APPROVED)
                .set(ActivityEnrollment::getStatus, ENROLL_CANCELLED));
        if (updated == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "报名状态已变化，请刷新");
        }

        log.info("学生取消活动报名: activityId={}, studentId={}", id, student.userId());
        return studentDetail(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ActivityVo sign(Long id) {
        AuthUser student = requireStudent("仅学生可以进行活动签到");
        Activity activity = activityMapper.selectById(id);
        if (activity == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "活动不存在");
        }
        LocalDateTime dbNow = systemMapper.selectNow();
        if (!STATUS_PUBLISHED.equals(activity.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "活动当前不可签到");
        }
        ActivityEnrollment enrollment = selectEnrollment(id, student.userId());
        if (enrollment == null || !ENROLL_APPROVED.equals(enrollment.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "仅审核通过的学生可以签到");
        }
        ActivitySignTask task = selectTask(id);
        if (task == null) {
            throw new BusinessException(ResultCode.CONFLICT, "签到任务尚未创建");
        }
        if (dbNow.isBefore(task.getOpenTime())) {
            throw new BusinessException(ResultCode.CONFLICT, "签到尚未开始");
        }
        if (!dbNow.isBefore(task.getCloseTime())) {
            throw new BusinessException(ResultCode.CONFLICT, "签到已结束");
        }

        ActivitySignRecord record = new ActivitySignRecord();
        record.setSignTaskId(task.getId());
        record.setEnrollmentId(enrollment.getId());
        record.setStudentId(student.userId());
        record.setSignTime(dbNow);
        try {
            signRecordMapper.insert(record);
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(ResultCode.CONFLICT, "已签到，请勿重复操作");
        }

        log.info("活动签到成功: activityId={}, studentId={}", id, student.userId());
        return studentDetail(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ActivityVo submitFeedback(Long id, SubmitActivityFeedbackRequest request) {
        AuthUser student = requireStudent("仅学生可以提交活动反馈");
        Activity activity = activityMapper.selectById(id);
        if (activity == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "活动不存在");
        }
        LocalDateTime dbNow = systemMapper.selectNow();
        if (STATUS_CANCELLED.equals(activity.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "活动已取消，不能提交反馈");
        }
        if (dbNow.isBefore(activity.getEndTime())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "活动结束后才能提交反馈");
        }
        ActivityEnrollment enrollment = selectEnrollment(id, student.userId());
        if (enrollment == null || !ENROLL_APPROVED.equals(enrollment.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "仅审核通过的学生可以提交反馈");
        }
        ActivityFeedback existing = selectFeedback(id, student.userId());
        if (existing != null) {
            throw new BusinessException(ResultCode.CONFLICT, "已提交过反馈");
        }
        String content = request.getContent() == null ? "" : request.getContent().trim();
        if (content.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "反馈内容不能为空");
        }

        ActivityFeedback feedback = new ActivityFeedback();
        feedback.setActivityId(id);
        feedback.setStudentId(student.userId());
        feedback.setEnrollmentId(enrollment.getId());
        feedback.setContent(content);
        feedback.setCreatedAt(dbNow);
        try {
            feedbackMapper.insert(feedback);
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(ResultCode.CONFLICT, "已提交过反馈");
        }

        log.info("活动反馈已提交: activityId={}, studentId={}", id, student.userId());
        return studentDetail(id);
    }

    // ------------------------------------------------------------------
    // 内部方法
    // ------------------------------------------------------------------

    private List<Integer> validateActivityTime(CreateActivityRequest request,
                                               LocalDateTime dbNow, int slotMinutes) {
        LocalDateTime start = request.getStartTime();
        LocalDateTime end = request.getEndTime();
        if (!start.toLocalDate().equals(end.toLocalDate())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "活动必须在同一天内开始和结束");
        }
        if (!start.isAfter(dbNow)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "活动开始时间必须晚于当前时间");
        }
        if (start.isAfter(dbNow.plusDays(ADVANCE_DAYS))) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "最多只能提前 " + ADVANCE_DAYS + " 天发布活动");
        }

        int startSlot = SeatTimeSlots.toSlot(start.toLocalTime(), slotMinutes);
        int endSlot = SeatTimeSlots.toSlot(end.toLocalTime(), slotMinutes);
        int openSlot = SeatTimeSlots.toSlot(OPEN_TIME, slotMinutes);
        int closeSlot = SeatTimeSlots.toSlot(CLOSE_TIME, slotMinutes);
        if (startSlot < openSlot || endSlot > closeSlot) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "活动时间必须在 08:00–22:00 之间");
        }
        if (endSlot <= startSlot) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "活动结束时间必须晚于开始时间");
        }
        if ((endSlot - startSlot) * slotMinutes > MAX_MINUTES) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "单次活动不能超过 4 小时");
        }
        if (!request.getEnrollDeadline().isAfter(dbNow)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "报名截止时间必须晚于当前时间");
        }
        if (!request.getEnrollDeadline().isBefore(start)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "报名截止时间必须早于活动开始时间");
        }
        return SeatTimeSlots.rangeSlots(start.toLocalTime(), end.toLocalTime(), slotMinutes);
    }

    private boolean hasOccupationConflict(Long roomId, java.time.LocalDate date, List<Integer> slots) {
        return roomReservationConflictCount(roomId, date, slots.get(0), slots.get(slots.size() - 1) + 1) > 0;
    }

    private int roomReservationConflictCount(Long roomId, java.time.LocalDate date, int startSlot, int endSlot) {
        return roomOccupationMapper.selectCount(Wrappers.<RoomOccupation>lambdaQuery()
                .eq(RoomOccupation::getRoomId, roomId)
                .eq(RoomOccupation::getOccupyDate, date)
                .ge(RoomOccupation::getSlotIndex, startSlot)
                .lt(RoomOccupation::getSlotIndex, endSlot)).intValue();
    }

    private ActivityVo detailForTeacher(Long id, LocalDateTime dbNow) {
        ActivityVo vo = activityMapper.selectActivityDetail(id, null);
        if (vo == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "活动不存在");
        }
        return fill(vo, dbNow);
    }

    private ActivityVo fill(ActivityVo vo, LocalDateTime dbNow) {
        if (vo == null) {
            return null;
        }
        vo.setActivityTypeText(TYPE_TEXTS.getOrDefault(vo.getActivityType(), vo.getActivityType()));
        vo.setStatusText(STATUS_TEXTS.getOrDefault(vo.getStatus(), vo.getStatus()));
        vo.setApprovedCount(zeroIfNull(vo.getApprovedCount()));
        vo.setPendingCount(zeroIfNull(vo.getPendingCount()));
        vo.setSignedCount(zeroIfNull(vo.getSignedCount()));
        vo.setFeedbackCount(zeroIfNull(vo.getFeedbackCount()));
        vo.setCanCancel(STATUS_PUBLISHED.equals(vo.getStatus())
                && vo.getStartTime() != null
                && dbNow.isBefore(vo.getStartTime()));
        vo.setCanEnroll(false);
        vo.setCanCancelEnrollment(false);
        vo.setCanSign(false);
        vo.setCanFeedback(false);
        vo.setMySigned(false);
        return vo;
    }

    private void fillEnrollment(ActivityEnrollmentVo vo) {
        vo.setStatusText(ENROLL_TEXTS.getOrDefault(vo.getStatus(), vo.getStatus()));
    }

    private ActivitySignTaskVo toTaskVo(ActivitySignTask task, int signedCount, LocalDateTime dbNow) {
        ActivitySignTaskVo vo = new ActivitySignTaskVo();
        vo.setId(task.getId());
        vo.setActivityId(task.getActivityId());
        vo.setOpenTime(task.getOpenTime());
        vo.setCloseTime(task.getCloseTime());
        String effectiveStatus = effectiveTaskStatus(task, dbNow);
        vo.setStatus(effectiveStatus);
        vo.setStatusText(TASK_TEXTS.getOrDefault(effectiveStatus, effectiveStatus));
        vo.setSignedCount(signedCount);
        return vo;
    }

    private String effectiveTaskStatus(ActivitySignTask task, LocalDateTime dbNow) {
        if (dbNow.isBefore(task.getOpenTime())) {
            return TASK_READY;
        }
        if (dbNow.isBefore(task.getCloseTime())) {
            return TASK_OPEN;
        }
        return TASK_CLOSED;
    }

    private boolean studentCanEnroll(ActivityVo vo, LocalDateTime dbNow) {
        String myStatus = vo.getMyEnrollmentStatus();
        boolean noBlockingEnrollment = myStatus == null
                || ENROLL_CANCELLED.equals(myStatus)
                || ENROLL_REJECTED.equals(myStatus);
        return STATUS_PUBLISHED.equals(vo.getStatus())
                && noBlockingEnrollment
                && dbNow.isBefore(vo.getEnrollDeadline())
                && vo.getApprovedCount() < vo.getCapacity();
    }

    private boolean studentCanCancelEnrollment(ActivityVo vo, LocalDateTime dbNow) {
        String myStatus = vo.getMyEnrollmentStatus();
        return (ENROLL_PENDING.equals(myStatus) || ENROLL_APPROVED.equals(myStatus))
                && dbNow.isBefore(vo.getStartTime());
    }

    private ActivityEnrollment selectEnrollment(Long activityId, Long studentId) {
        return enrollmentMapper.selectOne(Wrappers.<ActivityEnrollment>lambdaQuery()
                .eq(ActivityEnrollment::getActivityId, activityId)
                .eq(ActivityEnrollment::getStudentId, studentId)
                .last("LIMIT 1"));
    }

    private ActivitySignTask selectTask(Long activityId) {
        return signTaskMapper.selectOne(Wrappers.<ActivitySignTask>lambdaQuery()
                .eq(ActivitySignTask::getActivityId, activityId)
                .last("LIMIT 1"));
    }

    private ActivityFeedback selectFeedback(Long activityId, Long studentId) {
        return feedbackMapper.selectOne(Wrappers.<ActivityFeedback>lambdaQuery()
                .eq(ActivityFeedback::getActivityId, activityId)
                .eq(ActivityFeedback::getStudentId, studentId)
                .last("LIMIT 1"));
    }

    private Activity requireOwnedActivity(Long id) {
        AuthUser teacher = requireTeacher("仅教师可以管理活动");
        Activity activity = activityMapper.selectById(id);
        if (activity == null || !teacher.userId().equals(activity.getOrganizerId())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "活动不存在");
        }
        return activity;
    }

    private String validateActivityType(String activityType) {
        String type = activityType == null ? "" : activityType.trim();
        if (!TYPE_TEXTS.containsKey(type)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "不支持的活动类型");
        }
        return type;
    }

    private void validateActivityStatus(String status) {
        if (status != null && !status.isBlank() && !ACTIVITY_STATUSES.contains(status)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "不支持的活动状态: " + status);
        }
    }

    private int slotMinutes() {
        return seatRuleService.current().getSlotMinutes();
    }

    private Long currentUserId() {
        AuthUser user = LoginUserContext.get();
        return user == null ? null : user.userId();
    }

    private int zeroIfNull(Integer value) {
        return value == null ? 0 : value;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private void writeLog(Long operatorId, String action, Long bizId, String detail) {
        OperationLog logRow = new OperationLog();
        logRow.setOperatorId(operatorId);
        logRow.setAction(action);
        logRow.setBizType(BIZ_TYPE);
        logRow.setBizId(bizId);
        logRow.setDetail(detail != null && detail.length() > 500 ? detail.substring(0, 500) : detail);
        operationLogMapper.insert(logRow);
    }

    private AuthUser requireLogin() {
        AuthUser authUser = LoginUserContext.get();
        if (authUser == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "未登录");
        }
        return authUser;
    }

    private AuthUser requireTeacher(String message) {
        AuthUser authUser = requireLogin();
        if (!"TEACHER".equals(authUser.roleCode())) {
            throw new BusinessException(ResultCode.FORBIDDEN, message);
        }
        return authUser;
    }

    private AuthUser requireStudent(String message) {
        AuthUser authUser = requireLogin();
        if (!"STUDENT".equals(authUser.roleCode())) {
            throw new BusinessException(ResultCode.FORBIDDEN, message);
        }
        return authUser;
    }
}
