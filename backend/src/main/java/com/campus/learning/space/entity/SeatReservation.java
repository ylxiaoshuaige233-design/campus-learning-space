package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 座位预约主记录，对应表 seat_reservation。
 * 本轮只实现创建与取消，签到/暂离/结束字段留待下一轮。
 */
@Data
@TableName("seat_reservation")
public class SeatReservation {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long seatId;

    private LocalDate reserveDate;

    private LocalTime startTime;

    private LocalTime endTime;

    /** WAIT_CHECKIN / IN_USE / TEMP_LEAVE / FINISHED / CANCELLED / RELEASED */
    private String status;

    private LocalDateTime checkinDeadline;

    private LocalDateTime checkinTime;

    private LocalDateTime leaveStart;

    private LocalDateTime leaveDeadline;

    private LocalDateTime actualEndTime;

    /** NO_SHOW / LEAVE_TIMEOUT */
    private String releaseReason;

    private Integer lockVersion;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
