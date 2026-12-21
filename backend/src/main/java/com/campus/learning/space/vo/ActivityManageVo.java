package com.campus.learning.space.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 教师活动管理详情：活动、报名名单、签到任务与反馈。
 */
@Data
public class ActivityManageVo {

    private ActivityVo activity;

    private List<ActivityEnrollmentVo> enrollments;

    private ActivitySignTaskVo signTask;

    private List<FeedbackItem> feedbacks;

    /** 教师管理页展示的反馈行 */
    @Data
    public static class FeedbackItem {

        private Long id;

        private String studentName;

        private String studentNo;

        private String content;

        private LocalDateTime createdAt;
    }
}
