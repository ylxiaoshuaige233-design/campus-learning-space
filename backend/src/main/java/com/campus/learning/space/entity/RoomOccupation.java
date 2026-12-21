package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;

/**
 * 房间有效时段占用，对应表 room_occupation。
 * 课次写入时 source_type = COURSE_SESSION。
 */
@Data
@TableName("room_occupation")
public class RoomOccupation {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long roomId;

    private LocalDate occupyDate;

    private Integer slotIndex;

    private String sourceType;

    private Long sourceId;
}
