package com.campus.learning.space.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 信用事件来源摘要，只读联查座位预约或设备借用。
 */
@Data
public class CreditSourceVo {

    private String roomName;

    private String seatLabel;

    private LocalDate reserveDate;

    private LocalTime startTime;

    private LocalTime endTime;

    private String equipmentName;

    private Integer quantity;

    private LocalDateTime dueTime;
}
