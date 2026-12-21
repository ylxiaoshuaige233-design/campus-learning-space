package com.campus.learning.space.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.learning.space.common.AuthUser;
import com.campus.learning.space.common.LoginUserContext;
import com.campus.learning.space.common.ResultCode;
import com.campus.learning.space.common.SeatTimeSlots;
import com.campus.learning.space.dto.CreateSessionRequest;
import com.campus.learning.space.entity.Building;
import com.campus.learning.space.entity.Course;
import com.campus.learning.space.entity.CourseClass;
import com.campus.learning.space.entity.CourseClassStudent;
import com.campus.learning.space.entity.CourseSession;
import com.campus.learning.space.entity.Room;
import com.campus.learning.space.entity.RoomOccupation;
import com.campus.learning.space.exception.BusinessException;
import com.campus.learning.space.mapper.BuildingMapper;
import com.campus.learning.space.mapper.CourseClassMapper;
import com.campus.learning.space.mapper.CourseClassStudentMapper;
import com.campus.learning.space.mapper.CourseMapper;
import com.campus.learning.space.mapper.CourseSessionMapper;
import com.campus.learning.space.mapper.RoomMapper;
import com.campus.learning.space.mapper.RoomOccupationMapper;
import com.campus.learning.space.mapper.SystemMapper;
import com.campus.learning.space.service.SeatRuleService;
import com.campus.learning.space.service.TeachingService;
import com.campus.learning.space.vo.ClassStudentVo;
import com.campus.learning.space.vo.SessionVo;
import com.campus.learning.space.vo.TeacherCourseVo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 教师课程、名单与课次实现。
 * 所有归属校验都从 course.teacher_id 回溯，不接收前端 teacherId。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TeachingServiceImpl implements TeachingService {

    private static final String ROLE_TEACHER = "TEACHER";
    private static final String ROOM_TYPE_CLASSROOM = "CLASSROOM";
    private static final String ROOM_OPEN = "OPEN";
    private static final String SESSION_NORMAL = "NORMAL";
    private static final String SOURCE_TYPE_COURSE_SESSION = "COURSE_SESSION";

    private static final Map<String, String> SESSION_STATUS_TEXTS = Map.of(
            "NORMAL", "正常",
            "ADJUSTED", "已调整",
            "CANCELLED", "已取消");
    private static final Map<String, String> TASK_STATUS_TEXTS = Map.of(
            "OPEN", "进行中",
            "CLOSED", "已结束");

    private final CourseMapper courseMapper;
    private final CourseClassMapper courseClassMapper;
    private final CourseClassStudentMapper courseClassStudentMapper;
    private final CourseSessionMapper courseSessionMapper;
    private final RoomMapper roomMapper;
    private final BuildingMapper buildingMapper;
    private final RoomOccupationMapper roomOccupationMapper;
    private final SeatRuleService seatRuleService;
    private final SystemMapper systemMapper;

    @Override
    public List<TeacherCourseVo> listMyCourses() {
        AuthUser authUser = requireTeacher();
        List<Course> courses = courseMapper.selectByTeacher(authUser.userId());
        if (courses.isEmpty()) {
            return List.of();
        }
        List<Long> courseIds = courses.stream().map(Course::getId).toList();
        List<CourseClass> classes = courseClassMapper.selectList(
                Wrappers.<CourseClass>lambdaQuery()
                        .in(CourseClass::getCourseId, courseIds)
                        .orderByAsc(CourseClass::getId));

        List<TeacherCourseVo> result = new ArrayList<>(courses.size());
        for (Course course : courses) {
            TeacherCourseVo vo = new TeacherCourseVo();
            vo.setId(course.getId());
            vo.setCourseName(course.getCourseName());
            vo.setSemester(course.getSemester());
            vo.setStatus(course.getStatus());
            for (CourseClass courseClass : classes) {
                if (!course.getId().equals(courseClass.getCourseId())) {
                    continue;
                }
                TeacherCourseVo.ClassInfo info = new TeacherCourseVo.ClassInfo();
                info.setId(courseClass.getId());
                info.setClassName(courseClass.getClassName());
                info.setStudentCount(courseClassStudentMapper.selectCount(
                        Wrappers.<CourseClassStudent>lambdaQuery()
                                .eq(CourseClassStudent::getCourseClassId, courseClass.getId())));
                vo.getClasses().add(info);
            }
            result.add(vo);
        }
        return result;
    }

    @Override
    public List<ClassStudentVo> listClassStudents(Long classId) {
        AuthUser authUser = requireTeacher();
        assertClassOwner(classId, authUser.userId());
        return courseClassStudentMapper.selectStudents(classId);
    }

    @Override
    public List<SessionVo> listClassSessions(Long classId) {
        AuthUser authUser = requireTeacher();
        assertClassOwner(classId, authUser.userId());
        List<SessionVo> sessions = courseSessionMapper.selectSessionsByClass(classId);
        sessions.forEach(this::fillStatusTexts);
        return sessions;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SessionVo createSession(CreateSessionRequest request) {
        AuthUser authUser = requireTeacher();
        assertClassOwner(request.getCourseClassId(), authUser.userId());

        Room room = roomMapper.selectById(request.getRoomId());
        if (room == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "教室不存在");
        }
        if (!ROOM_TYPE_CLASSROOM.equals(room.getRoomType())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "只能选择教室类型的房间");
        }
        if (!ROOM_OPEN.equals(room.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "该教室当前未开放");
        }

        LocalDateTime dbNow = systemMapper.selectNow();
        LocalDate today = dbNow.toLocalDate();
        if (request.getSessionDate().isBefore(today)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "上课日期不能早于今天");
        }

        int slotMinutes = seatRuleService.current().getSlotMinutes();
        List<Integer> slots = SeatTimeSlots.rangeSlots(
                request.getStartTime(), request.getEndTime(), slotMinutes);

        CourseSession session = new CourseSession();
        session.setCourseClassId(request.getCourseClassId());
        session.setRoomId(request.getRoomId());
        session.setSessionDate(request.getSessionDate());
        session.setStartTime(request.getStartTime());
        session.setEndTime(request.getEndTime());
        session.setStatus(SESSION_NORMAL);
        courseSessionMapper.insert(session);

        try {
            for (Integer slotIndex : slots) {
                RoomOccupation occupation = new RoomOccupation();
                occupation.setRoomId(request.getRoomId());
                occupation.setOccupyDate(request.getSessionDate());
                occupation.setSlotIndex(slotIndex);
                occupation.setSourceType(SOURCE_TYPE_COURSE_SESSION);
                occupation.setSourceId(session.getId());
                roomOccupationMapper.insert(occupation);
            }
        } catch (DuplicateKeyException ex) {
            log.info("教室时段冲突: roomId={}, date={}, slots={}",
                    request.getRoomId(), request.getSessionDate(), slots);
            throw new BusinessException(ResultCode.CONFLICT, "该教室在所选时段已被占用");
        }

        SessionVo vo = new SessionVo();
        vo.setId(session.getId());
        vo.setSessionDate(session.getSessionDate());
        vo.setStartTime(session.getStartTime());
        vo.setEndTime(session.getEndTime());
        vo.setStatus(session.getStatus());
        vo.setStatusText(SESSION_STATUS_TEXTS.getOrDefault(session.getStatus(), session.getStatus()));
        vo.setRoomId(room.getId());
        vo.setRoomName(room.getRoomName());
        Building building = buildingMapper.selectById(room.getBuildingId());
        vo.setBuildingName(building == null ? null : building.getName());
        return vo;
    }

    private void assertClassOwner(Long classId, Long teacherId) {
        CourseClass courseClass = courseClassMapper.selectById(classId);
        if (courseClass == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "教学班不存在");
        }
        Course course = courseMapper.selectById(courseClass.getCourseId());
        if (course == null || !teacherId.equals(course.getTeacherId())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "教学班不存在");
        }
    }

    private void fillStatusTexts(SessionVo vo) {
        vo.setStatusText(SESSION_STATUS_TEXTS.getOrDefault(vo.getStatus(), vo.getStatus()));
        if (vo.getTaskStatus() != null) {
            vo.setTaskStatusText(TASK_STATUS_TEXTS.getOrDefault(vo.getTaskStatus(), vo.getTaskStatus()));
        }
    }

    private AuthUser requireTeacher() {
        AuthUser authUser = LoginUserContext.get();
        if (authUser == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "未登录，请先登录");
        }
        if (!ROLE_TEACHER.equals(authUser.roleCode())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "仅教师可以操作课程与签到");
        }
        return authUser;
    }
}
