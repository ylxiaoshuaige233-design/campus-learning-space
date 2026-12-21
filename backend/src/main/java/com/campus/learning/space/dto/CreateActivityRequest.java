package com.campus.learning.space.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 教师发布活动。组织者只从 JWT 获取。
 */
@Data
public class CreateActivityRequest {

    @NotBlank(message = "活动标题不能为空")
    @Size(max = 128, message = "活动标题不能超过 128 字")
    private String title;

    @NotBlank(message = "活动类型不能为空")
    private String activityType;

    @NotNull(message = "房间不能为空")
    private Long roomId;

    @NotNull(message = "开始时间不能为空")
    private LocalDateTime startTime;

    @NotNull(message = "结束时间不能为空")
    private LocalDateTime endTime;

    @NotNull(message = "人数上限不能为空")
    @Min(value = 1, message = "人数上限至少为 1")
    private Integer capacity;

    @NotNull(message = "报名截止时间不能为空")
    private LocalDateTime enrollDeadline;

    @Size(max = 255, message = "参与条件不能超过 255 字")
    private String joinCondition;

    @Size(max = 1000, message = "活动说明不能超过 1000 字")
    private String description;
}
