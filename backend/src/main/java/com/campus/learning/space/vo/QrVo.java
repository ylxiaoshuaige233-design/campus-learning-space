package com.campus.learning.space.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 动态二维码信息。
 */
@Data
public class QrVo {

    private Long taskId;

    private String token;

    private LocalDateTime expireAt;

    private LocalDateTime serverTime;

    private LocalDateTime closeTime;

    private String status;

    private String statusText;

    private Integer refreshSeconds;
}
