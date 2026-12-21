package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 研讨室 / 空闲教室申请，对应表 room_reservation。
 *
 * 审批通过后由 room_occupation 记录有效占用；
 * 申请本身在 PENDING 阶段不占用任何时间槽。
 */
@Data
@TableName("room_reservation")
public class RoomReservation {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 申请人 sys_user.id，只从 JWT 获取 */
    private Long applicantId;

    private Long roomId;

    private LocalDate reserveDate;

    private LocalTime startTime;

    private LocalTime endTime;

    private Integer peopleCount;

    private String purpose;

    /** PENDING / APPROVED / REJECTED / CANCELLED / FINISHED */
    private String status;

    private Long reviewerId;

    private LocalDateTime reviewTime;

    private String rejectReason;

    /** V1 不使用到场确认，字段保持为空 */
    private LocalDateTime arriveDeadline;

    private LocalDateTime arriveTime;

    private Long arriveOperatorId;

    private LocalDateTime actualEndTime;

    private String releaseReason;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
