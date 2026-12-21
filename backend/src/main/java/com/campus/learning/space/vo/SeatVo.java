package com.campus.learning.space.vo;

import lombok.Data;

/**
 * 选座页面的单个座位。
 */
@Data
public class SeatVo {

    private Long id;

    private String seatLabel;

    private Integer rowNo;

    private Integer colNo;

    /**
     * 页面展示状态：
     * AVAILABLE 可预约、OCCUPIED 所选时段已被占用、DISABLED 座位或房间未开放。
     */
    private String status;

    /** 座位表原始状态：OPEN / PAUSED / CLOSED */
    private String rawStatus;
}
