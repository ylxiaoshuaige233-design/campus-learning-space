package com.campus.learning.space.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员审核借用申请。驳回原因选填，写入 operation_log。
 */
@Data
public class ReviewEquipmentBorrowRequest {

    @NotNull(message = "审核结果不能为空")
    private Boolean approved;

    @Size(max = 500, message = "审核备注不能超过 500 字")
    private String remark;
}
