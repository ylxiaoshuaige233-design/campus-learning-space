package com.campus.learning.space.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 教师审核活动报名。
 */
@Data
public class ReviewActivityEnrollmentRequest {

    @NotNull(message = "审核结果不能为空")
    private Boolean approved;

    @Size(max = 255, message = "审核备注不能超过 255 字")
    private String remark;
}
