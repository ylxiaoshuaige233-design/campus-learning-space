package com.campus.learning.space.vo;

import lombok.Data;

/**
 * 设备台账展示对象。
 */
@Data
public class EquipmentVo {

    private Long id;

    private String name;

    private String category;

    private Integer totalQty;

    private Integer availableQty;

    private Integer lockedQty;

    private Integer borrowedQty;

    private Integer repairingQty;

    private String pickupLocation;

    private String status;

    private String statusText;
}
