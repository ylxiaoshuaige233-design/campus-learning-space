package com.campus.learning.space.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 教师端签到任务详情：任务、统计、学生名单、请假与补签申请一次返回。
 */
@Data
public class TaskDetailVo {

    private TaskInfo task;

    private Stats stats;

    private List<StudentRow> students = new ArrayList<>();

    private List<ApplicationRow> leaves = new ArrayList<>();

    private List<ApplicationRow> makeups = new ArrayList<>();

    @Data
    public static class TaskInfo {

        private Long id;

        private String courseName;

        private String className;

        private String roomName;

        private String buildingName;

        private LocalDate sessionDate;

        private LocalTime sessionStart;

        private LocalTime sessionEnd;

        private LocalDateTime openTime;

        private LocalDateTime closeTime;

        private String status;

        private String statusText;

        private LocalDateTime tokenExpireAt;

        private LocalDateTime serverTime;

        private Integer lateAfterMinutes;

        private Integer refreshSeconds;
    }

    @Data
    public static class Stats {

        private long total;

        private long normal;

        private long late;

        private long absent;

        private long leave;

        private long makeup;

        private long unsigned;

        private long pendingLeave;

        private long pendingMakeup;
    }

    @Data
    public static class StudentRow {

        private Long studentId;

        private String userNo;

        private String realName;

        private String resultStatus;

        private String resultText;

        private LocalDateTime signTime;

        private String leaveStatus;

        private String leaveStatusText;

        private String makeupStatus;

        private String makeupStatusText;
    }

    @Data
    public static class ApplicationRow {

        private Long id;

        private Long taskId;

        private Long studentId;

        private String userNo;

        private String studentName;

        private String reason;

        private String status;

        private String statusText;

        private LocalDateTime createdAt;

        private LocalDateTime reviewTime;

        private String reviewRemark;
    }
}
