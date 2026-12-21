package com.campus.learning.space.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 受理 / 完成 / 关闭操作请求。完成时维修结果由后端额外校验必填。
 */
@Data
public class RepairActionRequest {

    @Size(max = 500, message = "处理说明最多 500 字")
    private String remark;
}
