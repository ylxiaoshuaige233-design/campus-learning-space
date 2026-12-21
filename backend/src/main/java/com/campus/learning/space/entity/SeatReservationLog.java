package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 座位预约操作流水，对应表 seat_reservation_log（只追加）。
 */
@Data
@TableName("seat_reservation_log")
public class SeatReservationLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long reservationId;

    /** CREATE / CANCEL / CHECKIN / TEMP_LEAVE / RETURN / FINISH / RELEASE */
    private String action;

    private Long operatorId;

    private String remark;

    private LocalDateTime createdAt;
}
