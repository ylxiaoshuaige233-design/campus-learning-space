package com.campus.learning.space.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 服务健康状态。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class HealthVo {

    /** 服务运行状态 */
    private String status;

    /** 应用名称 */
    private String application;

    /** 服务端时间 */
    private LocalDateTime serverTime;
}
