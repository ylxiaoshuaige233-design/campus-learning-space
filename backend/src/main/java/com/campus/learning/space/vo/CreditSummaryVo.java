package com.campus.learning.space.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 个人信用概览。初始分未配置时 currentScore 为 null。
 */
@Data
@JsonInclude(JsonInclude.Include.ALWAYS)
public class CreditSummaryVo {

    private Integer initialScore;

    private Integer validDelta;

    private Integer currentScore;

    private Boolean scoreEnabled;

    private Integer eventCount;

    private Integer validActionCount;

    private Integer pendingAppealCount;

    private LocalDateTime restrictUntil;
}
