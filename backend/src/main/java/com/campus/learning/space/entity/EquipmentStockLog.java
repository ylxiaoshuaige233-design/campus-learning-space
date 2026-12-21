package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 设备库存变化流水，对应表 equipment_stock_log。
 * 只插入，不更新、不删除。
 */
@Data
@TableName("equipment_stock_log")
public class EquipmentStockLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long equipmentId;

    /** 可空：库存调整等非借用操作 */
    private Long borrowId;

    /** LOCK / RELEASE_LOCK / PICKUP / RETURN / ADJUST */
    private String changeType;

    private Integer quantity;

    private Integer availableAfter;

    private Integer lockedAfter;

    private Integer borrowedAfter;

    private Integer repairingAfter;

    private Long operatorId;

    private LocalDateTime createdAt;
}
