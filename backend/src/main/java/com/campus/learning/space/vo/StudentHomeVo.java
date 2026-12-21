package com.campus.learning.space.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 学生端首页：本人课程、待签到任务、签到记录、请假与补签申请。
 */
@Data
public class StudentHomeVo {

    private List<CourseCard> courses = new ArrayList<>();

    private List<TaskCard> pendingTasks = new ArrayList<>();

    private List<RecordRow> records = new ArrayList<>();

    private List<ApplyRow> leaves = new ArrayList<>();

    private List<ApplyRow> makeups = new ArrayList<>();

    @Data
    public static class CourseCard {

        private Long courseId;

        private String courseName;

        private String semester;

        private Long classId;

        private String className;

        private Long studentCount;
    }

    @Data
    public static class TaskCard {

        private Long taskId;

        private String courseName;

        private String className;

        private String roomName;

        private LocalDate sessionDate;

        private LocalTime startTime;

        private LocalTime endTime;

        private LocalDateTime openTime;

        private LocalDateTime closeTime;

        private String status;

        private String statusText;

        private String resultStatus;

        private String resultText;

        private LocalDateTime signTime;
    }

    @Data
    public static class RecordRow {

        private Long taskId;

        private String courseName;

        private String className;

        private LocalDate sessionDate;

        private LocalTime startTime;

        private LocalTime endTime;

        private String taskStatus;

        private LocalDateTime closeTime;

        private String resultStatus;

        private String resultText;

        private LocalDateTime signTime;
    }

    @Data
    public static class ApplyRow {

        private Long id;

        private Long taskId;

        private String courseName;

        private LocalDate sessionDate;

        private String reason;

        private String status;

        private String statusText;

        private LocalDateTime createdAt;

        private String reviewRemark;
    }
}
