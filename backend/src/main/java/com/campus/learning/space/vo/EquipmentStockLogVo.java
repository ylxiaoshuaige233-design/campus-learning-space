package com.campus.learning.space.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 设备库存流水展示对象。
 */
@Data
public class EquipmentStockLogVo {

    private Long id;

    private Long equipmentId;

    private Long borrowId;

    private String changeType;

    private String changeTypeText;

    private Integer quantity;

    private Integer availableAfter;

    private Integer lockedAfter;

    private Integer borrowedAfter;

    private Integer repairingAfter;

    private Long operatorId;

    private String operatorName;

    private LocalDateTime createdAt;
}
