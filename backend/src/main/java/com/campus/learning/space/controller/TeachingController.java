package com.campus.learning.space.controller;

import com.campus.learning.space.common.Result;
import com.campus.learning.space.dto.CreateSessionRequest;
import com.campus.learning.space.service.TeachingService;
import com.campus.learning.space.vo.ClassStudentVo;
import com.campus.learning.space.vo.SessionVo;
import com.campus.learning.space.vo.TeacherCourseVo;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 教师课程与课次接口。所有数据只来自当前登录教师。
 */
@RestController
@RequestMapping("/api/teaching")
@RequiredArgsConstructor
public class TeachingController {

    private final TeachingService teachingService;

    @GetMapping("/courses")
    public Result<List<TeacherCourseVo>> courses() {
        return Result.success(teachingService.listMyCourses());
    }

    @GetMapping("/classes/{classId}/students")
    public Result<List<ClassStudentVo>> students(@PathVariable Long classId) {
        return Result.success(teachingService.listClassStudents(classId));
    }

    @GetMapping("/classes/{classId}/sessions")
    public Result<List<SessionVo>> sessions(@PathVariable Long classId) {
        return Result.success(teachingService.listClassSessions(classId));
    }

    @PostMapping("/sessions")
    public Result<SessionVo> createSession(@Valid @RequestBody CreateSessionRequest request) {
        return Result.success("课次已创建", teachingService.createSession(request));
    }
}
