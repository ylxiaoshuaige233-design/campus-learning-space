package com.campus.learning.space.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 学生 / 教师提交信用申诉。
 */
@Data
public class SubmitCreditAppealRequest {

    @NotBlank(message = "申诉说明不能为空")
    @Size(max = 500, message = "申诉说明不能超过 500 字")
    private String reason;
}
