package com.campus.learning.space.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 学生登录后获取的签到页信息。
 * 不包含教师姓名、学生名单和统计，避免公开泄露。
 */
@Data
public class SignInfoVo {

    private Long taskId;

    private String courseName;

    private String className;

    private String roomName;

    private String buildingName;

    private LocalDate sessionDate;

    private LocalTime sessionStart;

    private LocalTime sessionEnd;

    private String status;

    private String statusText;

    private LocalDateTime serverTime;

    /** 当前是否可以提交签到 */
    private Boolean canSign;

    /** 不可签到时给学生的明确提示 */
    private String message;

    private String resultStatus;

    private String resultText;

    private LocalDateTime signTime;
}
