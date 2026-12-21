package com.campus.learning.space.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 提交座位预约的请求。
 * 不含 userId：当前用户只从 JWT 解析出的登录上下文获取。
 */
@Data
public class SeatReserveRequest {

    @NotNull(message = "座位不能为空")
    private Long seatId;

    @NotNull(message = "预约日期不能为空")
    private LocalDate reserveDate;

    @NotNull(message = "开始时间不能为空")
    @JsonFormat(pattern = "HH:mm")
    private LocalTime startTime;

    @NotNull(message = "结束时间不能为空")
    @JsonFormat(pattern = "HH:mm")
    private LocalTime endTime;
}
