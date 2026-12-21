package com.campus.learning.space.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员编辑设备基础信息，不直接修改库存数量。
 */
@Data
public class UpdateEquipmentRequest {

    @NotBlank(message = "设备名称不能为空")
    @Size(max = 64, message = "设备名称不能超过 64 字")
    private String name;

    @NotBlank(message = "设备分类不能为空")
    @Size(max = 32, message = "设备分类不能超过 32 字")
    private String category;

    @NotBlank(message = "领取地点不能为空")
    @Size(max = 128, message = "领取地点不能超过 128 字")
    private String pickupLocation;

    /** OPEN / PAUSED */
    @NotBlank(message = "设备状态不能为空")
    private String status;
}
