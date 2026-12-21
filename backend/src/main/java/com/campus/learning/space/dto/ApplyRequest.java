package com.campus.learning.space.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 请假 / 补签申请请求。
 */
@Data
public class ApplyRequest {

    @NotNull(message = "签到任务不能为空")
    private Long taskId;

    @NotBlank(message = "申请原因不能为空")
    @Size(max = 500, message = "申请原因不能超过 500 字")
    private String reason;
}
