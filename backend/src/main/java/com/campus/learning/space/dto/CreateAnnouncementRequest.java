package com.campus.learning.space.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 新建公告请求。publisherId 不接收，由登录上下文写入。
 */
@Data
public class CreateAnnouncementRequest {

    @NotBlank(message = "请填写公告标题")
    @Size(max = 128, message = "公告标题最多 128 字")
    private String title;

    @NotBlank(message = "请填写公告正文")
    @Size(max = 2000, message = "公告正文最多 2000 字")
    private String content;

    /** true 直接发布，false / 空 存草稿 */
    private Boolean publishNow;
}
