package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 学习设备台账，对应表 equipment。
 *
 * 四类库存数量始终满足：
 * available_qty + locked_qty + borrowed_qty + repairing_qty = total_qty，
 * 且均由数据库 CHECK 约束兜底，业务层只做条件更新。
 */
@Data
@TableName("equipment")
public class Equipment {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    private String category;

    private Integer totalQty;

    private Integer availableQty;

    private Integer lockedQty;

    private Integer borrowedQty;

    private Integer repairingQty;

    private String pickupLocation;

    /** OPEN / PAUSED */
    private String status;
}
