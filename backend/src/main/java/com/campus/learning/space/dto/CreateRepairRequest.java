package com.campus.learning.space.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 提交报修请求。reporterId 不接收，由登录上下文写入。
 */
@Data
public class CreateRepairRequest {

    /** ROOM / SEAT / EQUIPMENT */
    @NotBlank(message = "请选择报修对象类型")
    private String targetType;

    @NotNull(message = "请选择报修对象")
    private Long targetId;

    /** 设备报修数量，房间 / 座位忽略 */
    private Integer quantity;

    @NotBlank(message = "请填写问题说明")
    @Size(max = 1000, message = "问题说明最多 1000 字")
    private String description;
}
