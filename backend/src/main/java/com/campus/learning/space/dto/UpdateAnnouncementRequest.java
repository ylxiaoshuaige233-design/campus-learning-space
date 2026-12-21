package com.campus.learning.space.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 编辑公告请求，仅草稿或已下架公告可编辑。
 */
@Data
public class UpdateAnnouncementRequest {

    @NotBlank(message = "请填写公告标题")
    @Size(max = 128, message = "公告标题最多 128 字")
    private String title;

    @NotBlank(message = "请填写公告正文")
    @Size(max = 2000, message = "公告正文最多 2000 字")
    private String content;
}
