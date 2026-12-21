package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 报修工单，对应表 repair_ticket。
 * 状态：PENDING / PROCESSING / DONE / CLOSED。
 */
@Data
@TableName("repair_ticket")
public class RepairTicket {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long reporterId;

    /** ROOM / SEAT / EQUIPMENT */
    private String targetType;

    private Long targetId;

    /** 设备报修数量；房间、座位为空 */
    private Integer quantity;

    private String description;

    /** PENDING / PROCESSING / DONE / CLOSED */
    private String status;

    private Long handlerId;

    private String resultFeedback;

    /** 0 未暂停 / 1 已暂停；本期固定为 0 */
    private Integer pauseResource;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
