package com.campus.learning.space.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 教师新建课次请求。
 * 不接收教师 ID：归属只从 JWT 解析。
 */
@Data
public class CreateSessionRequest {

    @NotNull(message = "教学班不能为空")
    private Long courseClassId;

    @NotNull(message = "教室不能为空")
    private Long roomId;

    @NotNull(message = "上课日期不能为空")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate sessionDate;

    @NotNull(message = "开始时间不能为空")
    private LocalTime startTime;

    @NotNull(message = "结束时间不能为空")
    private LocalTime endTime;
}
