package com.campus.learning.space.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 教师本人课程，含教学班简要信息。
 */
@Data
public class TeacherCourseVo {

    private Long id;

    private String courseName;

    private String semester;

    private String status;

    private List<ClassInfo> classes = new ArrayList<>();

    @Data
    public static class ClassInfo {

        private Long id;

        private String className;

        private Long studentCount;
    }
}
