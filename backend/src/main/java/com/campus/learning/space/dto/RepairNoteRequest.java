package com.campus.learning.space.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 追加处理说明请求，说明必填。
 */
@Data
public class RepairNoteRequest {

    @NotBlank(message = "请填写处理说明")
    @Size(max = 500, message = "处理说明最多 500 字")
    private String remark;
}
