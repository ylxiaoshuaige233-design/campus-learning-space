package com.campus.learning.space.service;

import com.campus.learning.space.dto.ApplyRequest;
import com.campus.learning.space.dto.ReviewRequest;
import com.campus.learning.space.dto.SignRequest;
import com.campus.learning.space.vo.QrVo;
import com.campus.learning.space.vo.SignInfoVo;
import com.campus.learning.space.vo.StudentHomeVo;
import com.campus.learning.space.vo.TaskDetailVo;

/**
 * 课堂扫码签到：任务、动态令牌、签到、统计、请假与补签。
 */
public interface ClassAttendanceService {

    QrVo createTask(Long courseSessionId);

    TaskDetailVo taskDetail(Long taskId);

    QrVo taskToken(Long taskId);

    void closeTask(Long taskId);

    SignInfoVo signInfo(Long taskId, String token);

    SignInfoVo sign(SignRequest request);

    StudentHomeVo myHome();

    void applyLeave(ApplyRequest request);

    void applyMakeup(ApplyRequest request);

    void reviewLeave(Long leaveId, ReviewRequest request);

    void reviewMakeup(Long makeupId, ReviewRequest request);
}
