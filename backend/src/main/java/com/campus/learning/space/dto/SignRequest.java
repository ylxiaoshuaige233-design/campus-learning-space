package com.campus.learning.space.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 学生提交课堂签到的请求。
 */
@Data
public class SignRequest {

    @NotNull(message = "签到任务不能为空")
    private Long taskId;

    @NotBlank(message = "二维码令牌不能为空")
    private String token;
}
