package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;

/**
 * 座位的有效时段占用，对应表 seat_occupation。
 * uk_seat_slot(seat_id, occupy_date, slot_index) 是防并发重复预约的最终约束。
 */
@Data
@TableName("seat_occupation")
public class SeatOccupation {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long seatId;

    private LocalDate occupyDate;

    private Integer slotIndex;

    private Long reservationId;
}
