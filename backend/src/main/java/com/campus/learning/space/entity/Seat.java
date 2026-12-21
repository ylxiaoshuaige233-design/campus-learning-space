package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 座位，对应表 seat。
 */
@Data
@TableName("seat")
public class Seat {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 外键 room.id */
    private Long roomId;

    private String seatLabel;

    /** 行，从 1 开始 */
    private Integer rowNo;

    /** 列，从 1 开始 */
    private Integer colNo;

    /** OPEN / PAUSED / CLOSED */
    private String status;
}
