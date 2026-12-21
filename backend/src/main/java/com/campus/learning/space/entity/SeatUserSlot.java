package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;

/**
 * 同一账号的座位时段占用，对应表 seat_user_slot。
 * uk_user_slot(user_id, occupy_date, slot_index) 防止个人时段重叠。
 */
@Data
@TableName("seat_user_slot")
public class SeatUserSlot {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private LocalDate occupyDate;

    private Integer slotIndex;

    private Long reservationId;
}
