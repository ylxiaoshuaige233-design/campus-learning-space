package com.campus.learning.space.controller;

import com.campus.learning.space.common.Result;
import com.campus.learning.space.dto.ApplyRequest;
import com.campus.learning.space.dto.ReviewRequest;
import com.campus.learning.space.dto.SignRequest;
import com.campus.learning.space.service.ClassAttendanceService;
import com.campus.learning.space.vo.QrVo;
import com.campus.learning.space.vo.SignInfoVo;
import com.campus.learning.space.vo.StudentHomeVo;
import com.campus.learning.space.vo.TaskDetailVo;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 课堂扫码签到接口。
 * 身份只来自 JWT，教师只能操作本人课程的任务，学生只能操作本人名单内的任务。
 */
@RestController
@RequestMapping("/api/class-attendance")
@RequiredArgsConstructor
public class ClassAttendanceController {

    private final ClassAttendanceService classAttendanceService;

    /** 教师为课次创建签到任务，返回初始动态二维码令牌 */
    @PostMapping("/tasks")
    public Result<QrVo> createTask(@Valid @RequestBody CreateTaskRequest request) {
        return Result.success("签到任务已创建", classAttendanceService.createTask(request.courseSessionId()));
    }

    /** 教师查看任务、统计、名单与申请 */
    @GetMapping("/tasks/{taskId}")
    public Result<TaskDetailVo> taskDetail(@PathVariable Long taskId) {
        return Result.success(classAttendanceService.taskDetail(taskId));
    }

    /** 教师获取或刷新当前二维码令牌；旧令牌立即失效 */
    @GetMapping("/tasks/{taskId}/token")
    public Result<QrVo> taskToken(@PathVariable Long taskId) {
        return Result.success(classAttendanceService.taskToken(taskId));
    }

    /** 教师手动结束签到，不生成缺勤 */
    @PostMapping("/tasks/{taskId}/close")
    public Result<String> closeTask(@PathVariable Long taskId) {
        classAttendanceService.closeTask(taskId);
        return Result.success("签到已结束", null);
    }

    /** 学生登录后校验二维码并获取任务摘要 */
    @GetMapping("/sign-info")
    public Result<SignInfoVo> signInfo(@RequestParam Long taskId,
                                       @RequestParam(required = false) String token) {
        return Result.success(classAttendanceService.signInfo(taskId, token));
    }

    /** 学生提交签到 */
    @PostMapping("/sign")
    public Result<SignInfoVo> sign(@Valid @RequestBody SignRequest request) {
        return Result.success("签到成功", classAttendanceService.sign(request));
    }

    /** 学生本人课程、待签到任务、记录与申请 */
    @GetMapping("/my")
    public Result<StudentHomeVo> myHome() {
        return Result.success(classAttendanceService.myHome());
    }

    /** 学生提交请假申请 */
    @PostMapping("/leave")
    public Result<String> applyLeave(@Valid @RequestBody ApplyRequest request) {
        classAttendanceService.applyLeave(request);
        return Result.success("请假申请已提交", null);
    }

    /** 学生提交补签申请 */
    @PostMapping("/makeup")
    public Result<String> applyMakeup(@Valid @RequestBody ApplyRequest request) {
        classAttendanceService.applyMakeup(request);
        return Result.success("补签申请已提交", null);
    }

    /** 教师审核请假 */
    @PostMapping("/leaves/{id}/review")
    public Result<String> reviewLeave(@PathVariable Long id, @Valid @RequestBody ReviewRequest request) {
        classAttendanceService.reviewLeave(id, request);
        return Result.success(Boolean.TRUE.equals(request.getApproved()) ? "请假已通过" : "请假已驳回", null);
    }

    /** 教师审核补签 */
    @PostMapping("/makeups/{id}/review")
    public Result<String> reviewMakeup(@PathVariable Long id, @Valid @RequestBody ReviewRequest request) {
        classAttendanceService.reviewMakeup(id, request);
        return Result.success(Boolean.TRUE.equals(request.getApproved()) ? "补签已通过" : "补签已驳回", null);
    }

    /**
     * 创建任务只接收课次 ID，其余参数由后端固定规则计算。
     */
    public record CreateTaskRequest(@NotNull(message = "课次不能为空") Long courseSessionId) {
    }
}
