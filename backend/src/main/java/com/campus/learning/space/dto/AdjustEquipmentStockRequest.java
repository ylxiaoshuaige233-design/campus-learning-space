package com.campus.learning.space.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 管理员库存调整。delta 为正表示增加，为负表示减少；
 * 只调整 total_qty 与 available_qty，保持四类数量之和等于总数。
 */
@Data
public class AdjustEquipmentStockRequest {

    @NotNull(message = "调整数量不能为空")
    private Integer delta;
}
