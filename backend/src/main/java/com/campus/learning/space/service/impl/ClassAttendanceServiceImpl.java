package com.campus.learning.space.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.learning.space.common.AuthUser;
import com.campus.learning.space.common.LoginUserContext;
import com.campus.learning.space.common.ResultCode;
import com.campus.learning.space.dto.ApplyRequest;
import com.campus.learning.space.dto.ReviewRequest;
import com.campus.learning.space.dto.SignRequest;
import com.campus.learning.space.entity.AttendanceLeave;
import com.campus.learning.space.entity.AttendanceMakeup;
import com.campus.learning.space.entity.AttendanceRecord;
import com.campus.learning.space.entity.AttendanceTask;
import com.campus.learning.space.entity.Building;
import com.campus.learning.space.entity.Course;
import com.campus.learning.space.entity.CourseClass;
import com.campus.learning.space.entity.CourseSession;
import com.campus.learning.space.entity.OperationLog;
import com.campus.learning.space.entity.Room;
import com.campus.learning.space.exception.BusinessException;
import com.campus.learning.space.mapper.AttendanceLeaveMapper;
import com.campus.learning.space.mapper.AttendanceMakeupMapper;
import com.campus.learning.space.mapper.AttendanceRecordMapper;
import com.campus.learning.space.mapper.AttendanceTaskMapper;
import com.campus.learning.space.mapper.BuildingMapper;
import com.campus.learning.space.mapper.CourseClassMapper;
import com.campus.learning.space.mapper.CourseClassStudentMapper;
import com.campus.learning.space.mapper.CourseMapper;
import com.campus.learning.space.mapper.CourseSessionMapper;
import com.campus.learning.space.mapper.OperationLogMapper;
import com.campus.learning.space.mapper.RoomMapper;
import com.campus.learning.space.mapper.SystemMapper;
import com.campus.learning.space.service.ClassAttendanceService;
import com.campus.learning.space.vo.ClassStudentVo;
import com.campus.learning.space.vo.QrVo;
import com.campus.learning.space.vo.SignInfoVo;
import com.campus.learning.space.vo.StudentHomeVo;
import com.campus.learning.space.vo.TaskDetailVo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 课堂扫码签到实现。
 *
 * 并发控制：
 * 1. 签到与请假/补签审核都会先对 attendance_task 行加 FOR UPDATE，
 *    同一任务的写入串行化；
 * 2. attendance_record.uk_task_student 是最终防线，并发重复签到只会成功一条；
 * 3. 缺勤生成使用 INSERT ... SELECT ... NOT EXISTS，重复执行不会新增记录。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ClassAttendanceServiceImpl implements ClassAttendanceService {

    private static final String ROLE_TEACHER = "TEACHER";
    private static final String ROLE_STUDENT = "STUDENT";

    private static final String TASK_OPEN = "OPEN";
    private static final String TASK_CLOSED = "CLOSED";

    private static final String RESULT_NORMAL = "NORMAL";
    private static final String RESULT_LATE = "LATE";
    private static final String RESULT_ABSENT = "ABSENT";
    private static final String RESULT_LEAVE = "LEAVE";
    private static final String RESULT_MAKEUP = "MAKEUP";

    private static final String APPLY_PENDING = "PENDING";
    private static final String APPLY_APPROVED = "APPROVED";
    private static final String APPLY_REJECTED = "REJECTED";

    private static final String BIZ_LEAVE = "ATTENDANCE_LEAVE";
    private static final String BIZ_MAKEUP = "ATTENDANCE_MAKEUP";

    private static final int REFRESH_SECONDS = 60;
    private static final int LATE_AFTER_MINUTES = 10;
    private static final int OPEN_BEFORE_MINUTES = 15;
    private static final int CLOSE_AFTER_MINUTES = 15;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private static final Map<String, String> TASK_STATUS_TEXTS = Map.of(
            TASK_OPEN, "进行中",
            TASK_CLOSED, "已结束");
    private static final Map<String, String> RESULT_TEXTS = Map.of(
            RESULT_NORMAL, "正常",
            RESULT_LATE, "迟到",
            RESULT_ABSENT, "缺勤",
            RESULT_LEAVE, "请假",
            RESULT_MAKEUP, "补签");
    private static final Map<String, String> APPLY_STATUS_TEXTS = Map.of(
            APPLY_PENDING, "待审核",
            APPLY_APPROVED, "已通过",
            APPLY_REJECTED, "已驳回");

    private final AttendanceTaskMapper taskMapper;
    private final AttendanceRecordMapper recordMapper;
    private final AttendanceLeaveMapper leaveMapper;
    private final AttendanceMakeupMapper makeupMapper;
    private final CourseSessionMapper sessionMapper;
    private final CourseClassMapper classMapper;
    private final CourseMapper courseMapper;
    private final CourseClassStudentMapper classStudentMapper;
    private final RoomMapper roomMapper;
    private final BuildingMapper buildingMapper;
    private final OperationLogMapper operationLogMapper;
    private final SystemMapper systemMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public QrVo createTask(Long courseSessionId) {
        AuthUser authUser = requireTeacher();
        CourseSession session = sessionMapper.selectById(courseSessionId);
        if (session == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "课次不存在");
        }
        CourseClass courseClass = classMapper.selectById(session.getCourseClassId());
        Course course = courseClass == null ? null : courseMapper.selectById(courseClass.getCourseId());
        if (course == null || !authUser.userId().equals(course.getTeacherId())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "课次不存在");
        }
        if ("CANCELLED".equals(session.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "该课次已取消，不能发起签到");
        }

        LocalDateTime dbNow = systemMapper.selectNow();
        LocalDateTime sessionStart = LocalDateTime.of(session.getSessionDate(), session.getStartTime());
        LocalDateTime sessionEnd = LocalDateTime.of(session.getSessionDate(), session.getEndTime());
        LocalDateTime openTime = sessionStart.minusMinutes(OPEN_BEFORE_MINUTES);
        LocalDateTime closeTime = sessionStart.plusMinutes(CLOSE_AFTER_MINUTES);
        if (closeTime.isAfter(sessionEnd)) {
            closeTime = sessionEnd;
        }
        if (!closeTime.isAfter(dbNow)) {
            throw new BusinessException(ResultCode.CONFLICT, "课次已结束，不能发起签到");
        }

        AttendanceTask task = new AttendanceTask();
        task.setCourseSessionId(courseSessionId);
        task.setTeacherId(authUser.userId());
        task.setLateAfterMinutes(LATE_AFTER_MINUTES);
        task.setOpenTime(openTime);
        task.setCloseTime(closeTime);
        task.setTokenValue(newToken());
        task.setTokenExpireAt(minTime(dbNow.plusSeconds(REFRESH_SECONDS), closeTime));
        task.setRefreshSeconds(REFRESH_SECONDS);
        task.setStatus(TASK_OPEN);
        try {
            taskMapper.insert(task);
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(ResultCode.CONFLICT, "该课次已存在签到任务");
        }
        return toQrVo(task, dbNow);
    }

    @Override
    public TaskDetailVo taskDetail(Long taskId) {
        AuthUser authUser = requireTeacher();
        AttendanceTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "签到任务不存在");
        }
        TaskContext context = buildContext(task);
        assertTaskOwner(context, authUser.userId());

        LocalDateTime dbNow = systemMapper.selectNow();
        TaskDetailVo vo = new TaskDetailVo();
        vo.setTask(toTaskInfo(context, dbNow));

        List<ClassStudentVo> students = classStudentMapper.selectStudents(context.courseClass().getId());
        List<AttendanceRecord> records = recordMapper.selectList(
                Wrappers.<AttendanceRecord>lambdaQuery()
                        .eq(AttendanceRecord::getTaskId, taskId)
                        .orderByAsc(AttendanceRecord::getStudentId));
        List<TaskDetailVo.ApplicationRow> leaves = leaveMapper.selectRowsByTask(taskId);
        List<TaskDetailVo.ApplicationRow> makeups = makeupMapper.selectRowsByTask(taskId);
        leaves.forEach(row -> row.setStatusText(applyStatusText(row.getStatus())));
        makeups.forEach(row -> row.setStatusText(applyStatusText(row.getStatus())));

        Map<Long, AttendanceRecord> recordByStudent = new HashMap<>();
        for (AttendanceRecord record : records) {
            recordByStudent.put(record.getStudentId(), record);
        }
        Map<Long, String> leaveStatusByStudent = latestStatus(leaves);
        Map<Long, String> makeupStatusByStudent = latestStatus(makeups);

        TaskDetailVo.Stats stats = new TaskDetailVo.Stats();
        stats.setTotal(students.size());
        long normal = 0;
        long late = 0;
        long absent = 0;
        long leave = 0;
        long makeup = 0;

        for (ClassStudentVo student : students) {
            AttendanceRecord record = recordByStudent.get(student.getStudentId());
            TaskDetailVo.StudentRow row = new TaskDetailVo.StudentRow();
            row.setStudentId(student.getStudentId());
            row.setUserNo(student.getUserNo());
            row.setRealName(student.getRealName());
            if (record != null) {
                row.setResultStatus(record.getResultStatus());
                row.setResultText(resultText(record.getResultStatus()));
                row.setSignTime(record.getSignTime());
                switch (record.getResultStatus()) {
                    case RESULT_NORMAL -> normal++;
                    case RESULT_LATE -> late++;
                    case RESULT_ABSENT -> absent++;
                    case RESULT_LEAVE -> leave++;
                    case RESULT_MAKEUP -> makeup++;
                    default -> {
                    }
                }
            }
            row.setLeaveStatus(leaveStatusByStudent.get(student.getStudentId()));
            row.setLeaveStatusText(applyStatusText(row.getLeaveStatus()));
            row.setMakeupStatus(makeupStatusByStudent.get(student.getStudentId()));
            row.setMakeupStatusText(applyStatusText(row.getMakeupStatus()));
            vo.getStudents().add(row);
        }

        stats.setNormal(normal);
        stats.setLate(late);
        stats.setAbsent(absent);
        stats.setLeave(leave);
        stats.setMakeup(makeup);
        stats.setUnsigned(students.size() - normal - late - absent - leave - makeup);
        stats.setPendingLeave(leaves.stream().filter(a -> APPLY_PENDING.equals(a.getStatus())).count());
        stats.setPendingMakeup(makeups.stream().filter(a -> APPLY_PENDING.equals(a.getStatus())).count());
        vo.setStats(stats);
        vo.setLeaves(leaves);
        vo.setMakeups(makeups);
        return vo;
    }

    @Override
    public QrVo taskToken(Long taskId) {
        AuthUser authUser = requireTeacher();
        AttendanceTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "签到任务不存在");
        }
        assertTaskOwner(buildContext(task), authUser.userId());

        LocalDateTime dbNow = systemMapper.selectNow();
        if (!TASK_OPEN.equals(task.getStatus()) || !task.getCloseTime().isAfter(dbNow)) {
            throw new BusinessException(ResultCode.CONFLICT, "签到任务已结束");
        }
        if (task.getTokenExpireAt().isAfter(dbNow)) {
            return toQrVo(task, dbNow);
        }

        String oldToken = task.getTokenValue();
        String newToken = newToken();
        LocalDateTime newExpireAt = minTime(dbNow.plusSeconds(REFRESH_SECONDS), task.getCloseTime());
        int updated = taskMapper.update(null, Wrappers.<AttendanceTask>lambdaUpdate()
                .eq(AttendanceTask::getId, taskId)
                .eq(AttendanceTask::getStatus, TASK_OPEN)
                .eq(AttendanceTask::getTokenValue, oldToken)
                .set(AttendanceTask::getTokenValue, newToken)
                .set(AttendanceTask::getTokenExpireAt, newExpireAt));
        if (updated == 1) {
            task.setTokenValue(newToken);
            task.setTokenExpireAt(newExpireAt);
            return toQrVo(task, dbNow);
        }

        // 并发刷新时可能已被其他请求替换，返回数据库中的最新令牌
        AttendanceTask current = taskMapper.selectById(taskId);
        if (current == null || !TASK_OPEN.equals(current.getStatus())
                || !current.getCloseTime().isAfter(dbNow)) {
            throw new BusinessException(ResultCode.CONFLICT, "签到任务已结束");
        }
        return toQrVo(current, dbNow);
    }

    @Override
    public void closeTask(Long taskId) {
        AuthUser authUser = requireTeacher();
        AttendanceTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "签到任务不存在");
        }
        assertTaskOwner(buildContext(task), authUser.userId());

        int updated = taskMapper.update(null, Wrappers.<AttendanceTask>lambdaUpdate()
                .eq(AttendanceTask::getId, taskId)
                .eq(AttendanceTask::getStatus, TASK_OPEN)
                .set(AttendanceTask::getStatus, TASK_CLOSED));
        if (updated == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "签到任务已结束");
        }
    }

    @Override
    public SignInfoVo signInfo(Long taskId, String token) {
        AuthUser authUser = requireStudent();
        AttendanceTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "签到任务不存在");
        }
        requireInClass(taskId, authUser.userId());
        TaskContext context = buildContext(task);

        LocalDateTime dbNow = systemMapper.selectNow();
        SignInfoVo vo = toSignInfo(context, dbNow);
        AttendanceRecord record = findRecord(taskId, authUser.userId());
        fillResult(vo, record);

        if (!TASK_OPEN.equals(task.getStatus())) {
            vo.setCanSign(false);
            vo.setMessage("签到任务已结束");
        } else if (dbNow.isBefore(task.getOpenTime())) {
            vo.setCanSign(false);
            vo.setMessage("签到尚未开始");
        } else if (!task.getCloseTime().isAfter(dbNow)) {
            vo.setCanSign(false);
            vo.setMessage("签到任务已结束");
        } else if (!matchToken(task, token, dbNow)) {
            vo.setCanSign(false);
            vo.setMessage("二维码已失效，请重新扫码");
        } else if (record != null && !RESULT_LEAVE.equals(record.getResultStatus())) {
            vo.setCanSign(false);
            vo.setMessage("你已完成该课次签到");
        } else if (record != null) {
            vo.setCanSign(true);
            vo.setMessage("你已请假，仍可现场签到；签到后请假记录保留");
        } else {
            vo.setCanSign(true);
            vo.setMessage("可以签到");
        }
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SignInfoVo sign(SignRequest request) {
        AuthUser authUser = requireStudent();
        AttendanceTask task = taskMapper.selectTaskForUpdate(request.getTaskId());
        if (task == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "签到任务不存在");
        }
        requireInClass(task.getId(), authUser.userId());
        TaskContext context = buildContext(task);

        LocalDateTime dbNow = systemMapper.selectNow();
        if (!TASK_OPEN.equals(task.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "签到任务已结束");
        }
        if (dbNow.isBefore(task.getOpenTime())) {
            throw new BusinessException(ResultCode.CONFLICT, "签到尚未开始");
        }
        if (!task.getCloseTime().isAfter(dbNow)) {
            throw new BusinessException(ResultCode.CONFLICT, "签到任务已结束");
        }
        if (!matchToken(task, request.getToken(), dbNow)) {
            throw new BusinessException(ResultCode.CONFLICT, "二维码已失效，请重新扫码");
        }

        AttendanceRecord existing = findRecord(task.getId(), authUser.userId());
        if (existing != null && !RESULT_LEAVE.equals(existing.getResultStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "你已完成该课次签到");
        }

        LocalDateTime lateBoundary = LocalDateTime.of(
                context.session().getSessionDate(), context.session().getStartTime())
                .plusMinutes(task.getLateAfterMinutes());
        String resultStatus = dbNow.isAfter(lateBoundary) ? RESULT_LATE : RESULT_NORMAL;

        if (existing != null) {
            int updated = recordMapper.update(null, Wrappers.<AttendanceRecord>lambdaUpdate()
                    .eq(AttendanceRecord::getId, existing.getId())
                    .eq(AttendanceRecord::getResultStatus, RESULT_LEAVE)
                    .set(AttendanceRecord::getResultStatus, resultStatus)
                    .set(AttendanceRecord::getSignTime, dbNow)
                    .set(AttendanceRecord::getUsedToken, request.getToken()));
            if (updated == 0) {
                throw new BusinessException(ResultCode.CONFLICT, "你已完成该课次签到");
            }
            existing.setResultStatus(resultStatus);
            existing.setSignTime(dbNow);
        } else {
            AttendanceRecord record = new AttendanceRecord();
            record.setTaskId(task.getId());
            record.setStudentId(authUser.userId());
            record.setResultStatus(resultStatus);
            record.setSignTime(dbNow);
            record.setUsedToken(request.getToken());
            try {
                recordMapper.insert(record);
            } catch (DuplicateKeyException ex) {
                throw new BusinessException(ResultCode.CONFLICT, "你已完成该课次签到");
            }
            existing = record;
        }

        SignInfoVo vo = toSignInfo(context, dbNow);
        fillResult(vo, existing);
        vo.setCanSign(false);
        vo.setMessage("签到成功");
        return vo;
    }

    @Override
    public StudentHomeVo myHome() {
        AuthUser authUser = requireStudent();
        StudentHomeVo vo = new StudentHomeVo();
        vo.setCourses(classStudentMapper.selectStudentCourses(authUser.userId()));
        vo.setPendingTasks(taskMapper.selectStudentOpenTasks(authUser.userId(), systemMapper.selectNow()));
        vo.setRecords(recordMapper.selectMyRecords(authUser.userId()));
        vo.setLeaves(leaveMapper.selectRowsByStudent(authUser.userId()));
        vo.setMakeups(makeupMapper.selectRowsByStudent(authUser.userId()));

        vo.getPendingTasks().forEach(t -> {
            t.setStatusText(TASK_STATUS_TEXTS.getOrDefault(t.getStatus(), t.getStatus()));
            t.setResultText(resultText(t.getResultStatus()));
        });
        vo.getRecords().forEach(r -> r.setResultText(resultText(r.getResultStatus())));
        vo.getLeaves().forEach(a -> a.setStatusText(applyStatusText(a.getStatus())));
        vo.getMakeups().forEach(a -> a.setStatusText(applyStatusText(a.getStatus())));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void applyLeave(ApplyRequest request) {
        AuthUser authUser = requireStudent();
        AttendanceTask task = requireTaskForStudent(request.getTaskId(), authUser.userId());
        AttendanceRecord record = findRecord(task.getId(), authUser.userId());
        if (record != null && !RESULT_ABSENT.equals(record.getResultStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "当前出勤状态不能申请请假");
        }
        if (hasPendingLeave(task.getId(), authUser.userId())) {
            throw new BusinessException(ResultCode.CONFLICT, "你已有一条待审核的申请");
        }

        AttendanceLeave leave = new AttendanceLeave();
        leave.setTaskId(task.getId());
        leave.setStudentId(authUser.userId());
        leave.setReason(request.getReason());
        leave.setStatus(APPLY_PENDING);
        leaveMapper.insert(leave);
        writeLog(authUser.userId(), "ATTENDANCE_LEAVE_APPLY", BIZ_LEAVE, leave.getId(),
                "学生提交请假申请：" + request.getReason());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void applyMakeup(ApplyRequest request) {
        AuthUser authUser = requireStudent();
        AttendanceTask task = requireTaskForStudent(request.getTaskId(), authUser.userId());
        if (!TASK_CLOSED.equals(task.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "签到任务结束后才能申请补签");
        }
        AttendanceRecord record = findRecord(task.getId(), authUser.userId());
        if (record == null || !RESULT_ABSENT.equals(record.getResultStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "当前出勤状态不能申请补签");
        }
        if (hasPendingMakeup(task.getId(), authUser.userId())) {
            throw new BusinessException(ResultCode.CONFLICT, "你已有一条待审核的申请");
        }

        AttendanceMakeup makeup = new AttendanceMakeup();
        makeup.setTaskId(task.getId());
        makeup.setStudentId(authUser.userId());
        makeup.setReason(request.getReason());
        makeup.setStatus(APPLY_PENDING);
        makeupMapper.insert(makeup);
        writeLog(authUser.userId(), "ATTENDANCE_MAKEUP_APPLY", BIZ_MAKEUP, makeup.getId(),
                "学生提交补签申请：" + request.getReason());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reviewLeave(Long leaveId, ReviewRequest request) {
        AuthUser authUser = requireTeacher();
        AttendanceLeave leave = leaveMapper.selectById(leaveId);
        if (leave == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "请假申请不存在");
        }
        AttendanceTask task = taskMapper.selectTaskForUpdate(leave.getTaskId());
        if (task == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "签到任务不存在");
        }
        assertTaskOwner(buildContext(task), authUser.userId());
        if (!APPLY_PENDING.equals(leave.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "该申请已处理，请刷新");
        }

        boolean approved = Boolean.TRUE.equals(request.getApproved());
        LocalDateTime dbNow = systemMapper.selectNow();
        String status = approved ? APPLY_APPROVED : APPLY_REJECTED;
        int updated = leaveMapper.update(null, Wrappers.<AttendanceLeave>lambdaUpdate()
                .eq(AttendanceLeave::getId, leaveId)
                .eq(AttendanceLeave::getStatus, APPLY_PENDING)
                .set(AttendanceLeave::getStatus, status)
                .set(AttendanceLeave::getReviewerId, authUser.userId())
                .set(AttendanceLeave::getReviewTime, dbNow)
                .set(AttendanceLeave::getReviewRemark, request.getRemark()));
        if (updated == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "该申请已处理，请刷新");
        }

        if (approved) {
            AttendanceRecord record = findRecord(task.getId(), leave.getStudentId());
            if (record == null) {
                record = new AttendanceRecord();
                record.setTaskId(task.getId());
                record.setStudentId(leave.getStudentId());
                record.setResultStatus(RESULT_LEAVE);
                try {
                    recordMapper.insert(record);
                } catch (DuplicateKeyException ex) {
                    record = findRecord(task.getId(), leave.getStudentId());
                }
            } else if (RESULT_ABSENT.equals(record.getResultStatus())) {
                recordMapper.update(null, Wrappers.<AttendanceRecord>lambdaUpdate()
                        .eq(AttendanceRecord::getId, record.getId())
                        .eq(AttendanceRecord::getResultStatus, RESULT_ABSENT)
                        .set(AttendanceRecord::getResultStatus, RESULT_LEAVE));
            }
            if (record != null) {
                leaveMapper.update(null, Wrappers.<AttendanceLeave>lambdaUpdate()
                        .eq(AttendanceLeave::getId, leaveId)
                        .set(AttendanceLeave::getRecordId, record.getId()));
            }
        }

        writeLog(authUser.userId(), approved ? "ATTENDANCE_LEAVE_APPROVE" : "ATTENDANCE_LEAVE_REJECT",
                BIZ_LEAVE, leaveId, request.getRemark());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reviewMakeup(Long makeupId, ReviewRequest request) {
        AuthUser authUser = requireTeacher();
        AttendanceMakeup makeup = makeupMapper.selectById(makeupId);
        if (makeup == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "补签申请不存在");
        }
        AttendanceTask task = taskMapper.selectTaskForUpdate(makeup.getTaskId());
        if (task == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "签到任务不存在");
        }
        assertTaskOwner(buildContext(task), authUser.userId());
        if (!APPLY_PENDING.equals(makeup.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "该申请已处理，请刷新");
        }

        boolean approved = Boolean.TRUE.equals(request.getApproved());
        LocalDateTime dbNow = systemMapper.selectNow();
        String status = approved ? APPLY_APPROVED : APPLY_REJECTED;
        int updated = makeupMapper.update(null, Wrappers.<AttendanceMakeup>lambdaUpdate()
                .eq(AttendanceMakeup::getId, makeupId)
                .eq(AttendanceMakeup::getStatus, APPLY_PENDING)
                .set(AttendanceMakeup::getStatus, status)
                .set(AttendanceMakeup::getReviewerId, authUser.userId())
                .set(AttendanceMakeup::getReviewTime, dbNow)
                .set(AttendanceMakeup::getReviewRemark, request.getRemark()));
        if (updated == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "该申请已处理，请刷新");
        }

        if (approved) {
            AttendanceRecord record = findRecord(task.getId(), makeup.getStudentId());
            if (record == null) {
                record = new AttendanceRecord();
                record.setTaskId(task.getId());
                record.setStudentId(makeup.getStudentId());
                record.setResultStatus(RESULT_MAKEUP);
                try {
                    recordMapper.insert(record);
                } catch (DuplicateKeyException ex) {
                    record = findRecord(task.getId(), makeup.getStudentId());
                }
            } else if (RESULT_ABSENT.equals(record.getResultStatus())) {
                recordMapper.update(null, Wrappers.<AttendanceRecord>lambdaUpdate()
                        .eq(AttendanceRecord::getId, record.getId())
                        .eq(AttendanceRecord::getResultStatus, RESULT_ABSENT)
                        .set(AttendanceRecord::getResultStatus, RESULT_MAKEUP));
            } else {
                throw new BusinessException(ResultCode.CONFLICT, "该学生当前出勤状态不能补签");
            }
            if (record != null) {
                makeupMapper.update(null, Wrappers.<AttendanceMakeup>lambdaUpdate()
                        .eq(AttendanceMakeup::getId, makeupId)
                        .set(AttendanceMakeup::getRecordId, record.getId()));
            }
        }

        writeLog(authUser.userId(), approved ? "ATTENDANCE_MAKEUP_APPROVE" : "ATTENDANCE_MAKEUP_REJECT",
                BIZ_MAKEUP, makeupId, request.getRemark());
    }

    private AttendanceTask requireTaskForStudent(Long taskId, Long studentId) {
        AttendanceTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "签到任务不存在");
        }
        requireInClass(taskId, studentId);
        return task;
    }

    private void requireInClass(Long taskId, Long studentId) {
        if (classStudentMapper.countByTaskAndStudent(taskId, studentId) == 0) {
            throw new BusinessException(ResultCode.FORBIDDEN, "你不在该课次名单中");
        }
    }

    private boolean matchToken(AttendanceTask task, String token, LocalDateTime dbNow) {
        if (token == null || token.isBlank() || !token.equals(task.getTokenValue())) {
            return false;
        }
        return !dbNow.isAfter(task.getTokenExpireAt());
    }

    private AttendanceRecord findRecord(Long taskId, Long studentId) {
        return recordMapper.selectOne(Wrappers.<AttendanceRecord>lambdaQuery()
                .eq(AttendanceRecord::getTaskId, taskId)
                .eq(AttendanceRecord::getStudentId, studentId));
    }

    private boolean hasPendingLeave(Long taskId, Long studentId) {
        return leaveMapper.selectCount(Wrappers.<AttendanceLeave>lambdaQuery()
                .eq(AttendanceLeave::getTaskId, taskId)
                .eq(AttendanceLeave::getStudentId, studentId)
                .eq(AttendanceLeave::getStatus, APPLY_PENDING)) > 0;
    }

    private boolean hasPendingMakeup(Long taskId, Long studentId) {
        return makeupMapper.selectCount(Wrappers.<AttendanceMakeup>lambdaQuery()
                .eq(AttendanceMakeup::getTaskId, taskId)
                .eq(AttendanceMakeup::getStudentId, studentId)
                .eq(AttendanceMakeup::getStatus, APPLY_PENDING)) > 0;
    }

    private TaskContext buildContext(AttendanceTask task) {
        CourseSession session = sessionMapper.selectById(task.getCourseSessionId());
        if (session == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "签到任务不存在");
        }
        CourseClass courseClass = classMapper.selectById(session.getCourseClassId());
        Course course = courseClass == null ? null : courseMapper.selectById(courseClass.getCourseId());
        if (courseClass == null || course == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "签到任务不存在");
        }
        Room room = roomMapper.selectById(session.getRoomId());
        return new TaskContext(task, session, courseClass, course, room);
    }

    private void assertTaskOwner(TaskContext context, Long teacherId) {
        if (!teacherId.equals(context.task().getTeacherId())
                || !teacherId.equals(context.course().getTeacherId())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "签到任务不存在");
        }
    }

    private TaskDetailVo.TaskInfo toTaskInfo(TaskContext context, LocalDateTime dbNow) {
        AttendanceTask task = context.task();
        CourseSession session = context.session();
        TaskDetailVo.TaskInfo info = new TaskDetailVo.TaskInfo();
        info.setId(task.getId());
        info.setCourseName(context.course().getCourseName());
        info.setClassName(context.courseClass().getClassName());
        if (context.room() != null) {
            info.setRoomName(context.room().getRoomName());
            Building building = buildingMapper.selectById(context.room().getBuildingId());
            info.setBuildingName(building == null ? null : building.getName());
        }
        info.setSessionDate(session.getSessionDate());
        info.setSessionStart(session.getStartTime());
        info.setSessionEnd(session.getEndTime());
        info.setOpenTime(task.getOpenTime());
        info.setCloseTime(task.getCloseTime());
        info.setStatus(task.getStatus());
        info.setStatusText(TASK_STATUS_TEXTS.getOrDefault(task.getStatus(), task.getStatus()));
        info.setTokenExpireAt(task.getTokenExpireAt());
        info.setServerTime(dbNow);
        info.setLateAfterMinutes(task.getLateAfterMinutes());
        info.setRefreshSeconds(task.getRefreshSeconds());
        return info;
    }

    private SignInfoVo toSignInfo(TaskContext context, LocalDateTime dbNow) {
        AttendanceTask task = context.task();
        CourseSession session = context.session();
        SignInfoVo vo = new SignInfoVo();
        vo.setTaskId(task.getId());
        vo.setCourseName(context.course().getCourseName());
        vo.setClassName(context.courseClass().getClassName());
        if (context.room() != null) {
            vo.setRoomName(context.room().getRoomName());
            Building building = buildingMapper.selectById(context.room().getBuildingId());
            vo.setBuildingName(building == null ? null : building.getName());
        }
        vo.setSessionDate(session.getSessionDate());
        vo.setSessionStart(session.getStartTime());
        vo.setSessionEnd(session.getEndTime());
        vo.setStatus(task.getStatus());
        vo.setStatusText(TASK_STATUS_TEXTS.getOrDefault(task.getStatus(), task.getStatus()));
        vo.setServerTime(dbNow);
        vo.setCanSign(false);
        return vo;
    }

    private QrVo toQrVo(AttendanceTask task, LocalDateTime dbNow) {
        QrVo vo = new QrVo();
        vo.setTaskId(task.getId());
        vo.setToken(task.getTokenValue());
        vo.setExpireAt(task.getTokenExpireAt());
        vo.setServerTime(dbNow);
        vo.setCloseTime(task.getCloseTime());
        vo.setStatus(task.getStatus());
        vo.setStatusText(TASK_STATUS_TEXTS.getOrDefault(task.getStatus(), task.getStatus()));
        vo.setRefreshSeconds(task.getRefreshSeconds());
        return vo;
    }

    private void fillResult(SignInfoVo vo, AttendanceRecord record) {
        if (record == null) {
            return;
        }
        vo.setResultStatus(record.getResultStatus());
        vo.setResultText(resultText(record.getResultStatus()));
        vo.setSignTime(record.getSignTime());
    }

    private Map<Long, String> latestStatus(List<TaskDetailVo.ApplicationRow> rows) {
        Map<Long, String> result = new HashMap<>();
        for (TaskDetailVo.ApplicationRow row : rows) {
            result.putIfAbsent(row.getStudentId(), row.getStatus());
        }
        return result;
    }

    private String resultText(String status) {
        return status == null ? null : RESULT_TEXTS.getOrDefault(status, status);
    }

    private String applyStatusText(String status) {
        return status == null ? null : APPLY_STATUS_TEXTS.getOrDefault(status, status);
    }

    private String newToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private LocalDateTime minTime(LocalDateTime first, LocalDateTime second) {
        return first.isBefore(second) ? first : second;
    }

    private void writeLog(Long operatorId, String action, String bizType, Long bizId, String detail) {
        OperationLog logRow = new OperationLog();
        logRow.setOperatorId(operatorId);
        logRow.setAction(action);
        logRow.setBizType(bizType);
        logRow.setBizId(bizId);
        logRow.setDetail(cut(detail));
        operationLogMapper.insert(logRow);
    }

    private String cut(String text) {
        if (text == null) {
            return null;
        }
        return text.length() > 500 ? text.substring(0, 500) : text;
    }

    private AuthUser requireTeacher() {
        AuthUser authUser = LoginUserContext.get();
        if (authUser == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "未登录，请先登录");
        }
        if (!ROLE_TEACHER.equals(authUser.roleCode())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "仅教师可以操作课堂签到任务");
        }
        return authUser;
    }

    private AuthUser requireStudent() {
        AuthUser authUser = LoginUserContext.get();
        if (authUser == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "未登录，请先登录");
        }
        if (!ROLE_STUDENT.equals(authUser.roleCode())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "仅学生可以提交课堂签到");
        }
        return authUser;
    }

    private record TaskContext(AttendanceTask task,
                               CourseSession session,
                               CourseClass courseClass,
                               Course course,
                               Room room) {
    }
}
