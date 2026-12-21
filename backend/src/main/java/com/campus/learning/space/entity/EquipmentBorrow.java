package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 设备借用主记录，对应表 equipment_borrow。
 *
 * 状态：PENDING / APPROVED / REJECTED / CANCELLED / EXPIRED / BORROWED / RETURNED。
 * 逾期不新增状态，只把 overdue_flag 置 1。
 */
@Data
@TableName("equipment_borrow")
public class EquipmentBorrow {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long equipmentId;

    private Long applicantId;

    private Integer quantity;

    private String status;

    private Long reviewerId;

    private LocalDateTime reviewTime;

    /** 审核通过后未领取的过期时间 */
    private LocalDateTime lockExpireTime;

    private LocalDateTime pickupTime;

    private Long pickupAdminId;

    /** 应还时间，领取时写入 */
    private LocalDateTime dueTime;

    private LocalDateTime returnTime;

    private Long returnAdminId;

    private String returnRemark;

    /** 0 未形成逾期事件 / 1 已形成 */
    private Integer overdueFlag;
}
