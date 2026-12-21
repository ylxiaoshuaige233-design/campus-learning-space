package com.campus.learning.space.vo;

import lombok.Data;

/**
 * 房间展示对象。
 */
@Data
public class RoomVo {

    private Long id;

    private Long buildingId;

    private String buildingName;

    private String roomName;

    private Integer floorNo;

    /** STUDY / SEMINAR / CLASSROOM */
    private String roomType;

    private Integer capacity;

    private String equipmentDesc;

    /** OPEN / PAUSED / CLOSED */
    private String status;
}
