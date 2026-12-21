package com.campus.learning.space.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理员信用处置。扣分由服务端按事件类型读取 sys_config，不接受前端传入。
 */
@Data
public class CreateCreditActionRequest {

    /** 可选的预约限制截止时间，必须晚于数据库当前时间 */
    private LocalDateTime restrictUntil;

    @Size(max = 255, message = "处置备注不能超过 255 字")
    private String remark;
}
