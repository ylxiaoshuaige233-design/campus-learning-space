package com.campus.learning.space.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 教师提交教室预约申请。
 * 不接收申请人 ID：归属只从 JWT 解析。
 */
@Data
public class CreateRoomReservationRequest {

    @NotNull(message = "房间不能为空")
    private Long roomId;

    @NotNull(message = "预约日期不能为空")
    private LocalDate reserveDate;

    @NotNull(message = "开始时间不能为空")
    private LocalTime startTime;

    @NotNull(message = "结束时间不能为空")
    private LocalTime endTime;

    @NotNull(message = "使用人数不能为空")
    @Min(value = 1, message = "使用人数至少为 1")
    private Integer peopleCount;

    @NotBlank(message = "用途不能为空")
    @Size(max = 255, message = "用途不能超过 255 字")
    private String purpose;
}
