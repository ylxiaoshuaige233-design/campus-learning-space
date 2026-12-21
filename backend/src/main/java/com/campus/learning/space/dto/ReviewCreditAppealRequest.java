package com.campus.learning.space.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员审核信用申诉。
 */
@Data
public class ReviewCreditAppealRequest {

    @NotNull(message = "审核结果不能为空")
    private Boolean approved;

    @Size(max = 255, message = "审核备注不能超过 255 字")
    private String remark;
}
