package com.campus.learning.space.service;

import com.campus.learning.space.dto.CreateSessionRequest;
import com.campus.learning.space.vo.ClassStudentVo;
import com.campus.learning.space.vo.SessionVo;
import com.campus.learning.space.vo.TeacherCourseVo;

import java.util.List;

/**
 * 教师课程、班级、名单与课次。
 */
public interface TeachingService {

    List<TeacherCourseVo> listMyCourses();

    List<ClassStudentVo> listClassStudents(Long classId);

    List<SessionVo> listClassSessions(Long classId);

    SessionVo createSession(CreateSessionRequest request);
}
