package com.campus.learning.space.controller;

import com.campus.learning.space.common.Result;
import com.campus.learning.space.dto.CreateActivityRequest;
import com.campus.learning.space.dto.CreateActivitySignTaskRequest;
import com.campus.learning.space.dto.ReviewActivityEnrollmentRequest;
import com.campus.learning.space.dto.SubmitActivityFeedbackRequest;
import com.campus.learning.space.service.ActivityService;
import com.campus.learning.space.vo.ActivityManageVo;
import com.campus.learning.space.vo.ActivitySignTaskVo;
import com.campus.learning.space.vo.ActivityVo;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 学习活动接口。
 * 教师接口与学生接口共用一个控制器，角色与归属校验在 Service 内完成。
 */
@RestController
@RequestMapping("/api/activities")
@RequiredArgsConstructor
public class ActivityController {

    private final ActivityService activityService;

    // ---------------- 教师端 ----------------

    /** 发布活动并写入房间占用 */
    @PostMapping
    public Result<ActivityVo> publish(@Valid @RequestBody CreateActivityRequest request) {
        return Result.success("活动发布成功", activityService.publish(request));
    }

    /** 教师本人活动列表 */
    @GetMapping("/mine")
    public Result<List<ActivityVo>> mine(@RequestParam(required = false) String status) {
        return Result.success(activityService.listMine(status));
    }

    /** 教师活动管理详情 */
    @GetMapping("/{id}/manage")
    public Result<ActivityManageVo> manage(@PathVariable Long id) {
        return Result.success(activityService.manage(id));
    }

    /** 开始前取消活动并释放占用 */
    @PostMapping("/{id}/cancel")
    public Result<ActivityVo> cancel(@PathVariable Long id) {
        return Result.success("活动已取消", activityService.cancel(id));
    }

    /** 审核报名 */
    @PostMapping("/{id}/enrollments/{enrollmentId}/review")
    public Result<ActivityManageVo> review(@PathVariable Long id,
                                           @PathVariable Long enrollmentId,
                                           @Valid @RequestBody ReviewActivityEnrollmentRequest request) {
        return Result.success("审核完成", activityService.reviewEnrollment(id, enrollmentId, request));
    }

    /** 创建活动签到任务 */
    @PostMapping("/{id}/sign-task")
    public Result<ActivitySignTaskVo> createSignTask(@PathVariable Long id,
                                                     @Valid @RequestBody CreateActivitySignTaskRequest request) {
        return Result.success("签到任务已创建", activityService.createSignTask(id, request));
    }

    // ---------------- 学生端 ----------------

    /** 可报名活动列表 */
    @GetMapping
    public Result<List<ActivityVo>> list(@RequestParam(required = false) String activityType,
                                         @RequestParam(required = false) String keyword) {
        return Result.success(activityService.listForStudent(activityType, keyword));
    }

    /** 我的报名记录 */
    @GetMapping("/my")
    public Result<List<ActivityVo>> myEnrollments() {
        return Result.success(activityService.listMyEnrollments());
    }

    /** 活动详情 */
    @GetMapping("/{id}")
    public Result<ActivityVo> detail(@PathVariable Long id) {
        return Result.success(activityService.studentDetail(id));
    }

    /** 报名 */
    @PostMapping("/{id}/enroll")
    public Result<ActivityVo> enroll(@PathVariable Long id) {
        return Result.success("报名已提交，等待教师审核", activityService.enroll(id));
    }

    /** 取消报名 */
    @PostMapping("/{id}/cancel-enrollment")
    public Result<ActivityVo> cancelEnrollment(@PathVariable Long id) {
        return Result.success("已取消报名", activityService.cancelEnrollment(id));
    }

    /** 活动签到 */
    @PostMapping("/{id}/sign")
    public Result<ActivityVo> sign(@PathVariable Long id) {
        return Result.success("签到成功", activityService.sign(id));
    }

    /** 提交活动反馈 */
    @PostMapping("/{id}/feedback")
    public Result<ActivityVo> feedback(@PathVariable Long id,
                                       @Valid @RequestBody SubmitActivityFeedbackRequest request) {
        return Result.success("反馈已提交", activityService.submitFeedback(id, request));
    }
}
