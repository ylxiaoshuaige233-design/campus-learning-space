package com.campus.learning.space.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 请假 / 补签审核请求。
 */
@Data
public class ReviewRequest {

    @NotNull(message = "审核结果不能为空")
    private Boolean approved;

    @Size(max = 255, message = "审核备注不能超过 255 字")
    private String remark;
}
