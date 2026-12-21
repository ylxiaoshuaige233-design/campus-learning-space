package com.campus.learning.space.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 课次展示对象，带签到任务摘要。
 */
@Data
public class SessionVo {

    private Long id;

    private LocalDate sessionDate;

    private LocalTime startTime;

    private LocalTime endTime;

    /** NORMAL / ADJUSTED / CANCELLED */
    private String status;

    private String statusText;

    private Long roomId;

    private String roomName;

    private String buildingName;

    private Long taskId;

    private String taskStatus;

    private String taskStatusText;

    private LocalDateTime openTime;

    private LocalDateTime closeTime;
}
