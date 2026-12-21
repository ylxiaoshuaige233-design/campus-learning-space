package com.campus.learning.space.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 教师创建活动签到任务。
 */
@Data
public class CreateActivitySignTaskRequest {

    @NotNull(message = "签到开始时间不能为空")
    private LocalDateTime openTime;

    @NotNull(message = "签到结束时间不能为空")
    private LocalDateTime closeTime;
}
