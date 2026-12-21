package com.campus.learning.space.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员新增设备。初始可用数量等于总数，其余库存为 0。
 */
@Data
public class CreateEquipmentRequest {

    @NotBlank(message = "设备名称不能为空")
    @Size(max = 64, message = "设备名称不能超过 64 字")
    private String name;

    @NotBlank(message = "设备分类不能为空")
    @Size(max = 32, message = "设备分类不能超过 32 字")
    private String category;

    @NotNull(message = "设备总数不能为空")
    @Min(value = 1, message = "设备总数至少为 1")
    private Integer totalQty;

    @NotBlank(message = "领取地点不能为空")
    @Size(max = 128, message = "领取地点不能超过 128 字")
    private String pickupLocation;
}
