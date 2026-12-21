package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 房间，对应表 room。
 */
@Data
@TableName("room")
public class Room {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 外键 building.id */
    private Long buildingId;

    private String roomName;

    private Integer floorNo;

    /** STUDY / SEMINAR / CLASSROOM */
    private String roomType;

    private Integer capacity;

    /** 房间已有设备条件（文字） */
    private String equipmentDesc;

    /** OPEN / PAUSED / CLOSED */
    private String status;
}
