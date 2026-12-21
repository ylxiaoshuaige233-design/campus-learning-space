package com.campus.learning.space.vo;

import lombok.Data;

/**
 * 教学班学生名单。
 */
@Data
public class ClassStudentVo {

    private Long studentId;

    /** 学号 */
    private String userNo;

    private String realName;
}
