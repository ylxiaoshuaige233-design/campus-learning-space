package com.campus.learning.space.service;

import com.campus.learning.space.dto.CreateActivityRequest;
import com.campus.learning.space.dto.CreateActivitySignTaskRequest;
import com.campus.learning.space.dto.ReviewActivityEnrollmentRequest;
import com.campus.learning.space.dto.SubmitActivityFeedbackRequest;
import com.campus.learning.space.vo.ActivityManageVo;
import com.campus.learning.space.vo.ActivitySignTaskVo;
import com.campus.learning.space.vo.ActivityVo;

import java.util.List;

/**
 * 学习活动业务。
 * 教师负责发布、管理和审核；学生负责报名、签到和反馈。
 */
public interface ActivityService {

    /** 教师发布活动，写入 ACTIVITY 房间占用 */
    ActivityVo publish(CreateActivityRequest request);

    /** 教师本人活动列表 */
    List<ActivityVo> listMine(String status);

    /** 教师管理详情 */
    ActivityManageVo manage(Long id);

    /** 教师开始前取消活动并释放占用 */
    ActivityVo cancel(Long id);

    /** 教师审核报名 */
    ActivityManageVo reviewEnrollment(Long activityId, Long enrollmentId,
                                      ReviewActivityEnrollmentRequest request);

    /** 教师创建签到任务 */
    ActivitySignTaskVo createSignTask(Long activityId, CreateActivitySignTaskRequest request);

    /** 学生可报名活动列表 */
    List<ActivityVo> listForStudent(String activityType, String keyword);

    /** 学生我的报名 */
    List<ActivityVo> listMyEnrollments();

    /** 学生活动详情 */
    ActivityVo studentDetail(Long id);

    /** 学生报名 */
    ActivityVo enroll(Long id);

    /** 学生取消报名 */
    ActivityVo cancelEnrollment(Long id);

    /** 学生签到 */
    ActivityVo sign(Long id);

    /** 学生提交反馈 */
    ActivityVo submitFeedback(Long id, SubmitActivityFeedbackRequest request);
}
