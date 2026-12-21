package com.campus.learning.space.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 教室预约展示对象，直接由 Mapper 联表查询返回。
 */
@Data
public class RoomReservationVo {

    private Long id;

    private Long roomId;

    private String roomName;

    private String buildingName;

    /** SEMINAR / CLASSROOM */
    private String roomType;

    private Integer capacity;

    private Long applicantId;

    private String applicantName;

    private String applicantUserNo;

    private LocalDate reserveDate;

    private LocalTime startTime;

    private LocalTime endTime;

    private Integer peopleCount;

    private String purpose;

    private String status;

    private String statusText;

    private String reviewerName;

    private LocalDateTime reviewTime;

    private String rejectReason;

    private LocalDateTime actualEndTime;

    private String releaseReason;

    private LocalDateTime createdAt;

    /** 当前是否允许申请人取消 */
    private Boolean canCancel;
}
