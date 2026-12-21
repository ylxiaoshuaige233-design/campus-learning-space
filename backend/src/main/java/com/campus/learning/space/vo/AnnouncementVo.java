package com.campus.learning.space.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 公告展示对象。
 */
@Data
public class AnnouncementVo {

    private Long id;

    private Long publisherId;

    private String publisherName;

    private String title;

    private String content;

    private String status;

    private String statusText;

    private LocalDateTime publishTime;
}
