package com.campus.learning.space.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 学生 / 教师提交借用申请，申请人只从 JWT 获取。
 */
@Data
public class ApplyEquipmentBorrowRequest {

    @NotNull(message = "借用数量不能为空")
    @Min(value = 1, message = "借用数量至少为 1")
    private Integer quantity;
}
