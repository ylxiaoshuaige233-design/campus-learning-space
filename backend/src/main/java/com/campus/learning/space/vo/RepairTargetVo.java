package com.campus.learning.space.vo;

import lombok.Data;

/**
 * 报修目标摘要，由房间 / 座位 / 设备只读联查装填。
 */
@Data
public class RepairTargetVo {

    private Long id;

    private String buildingName;

    private String roomName;

    private String roomType;

    private String seatLabel;

    private String equipmentName;

    private Integer totalQty;
}
