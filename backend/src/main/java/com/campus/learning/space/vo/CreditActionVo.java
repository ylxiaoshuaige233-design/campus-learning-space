package com.campus.learning.space.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 信用处置展示对象。scoreDelta 与 restrictUntil 可为空，需显式输出 null。
 */
@Data
@JsonInclude(JsonInclude.Include.ALWAYS)
public class CreditActionVo {

    private Long id;

    private Integer scoreDelta;

    /** score_delta 是否已按 sys_config 配置 */
    private Boolean scoreConfigured;

    private LocalDateTime restrictUntil;

    private String status;

    private String statusText;

    private Long revokedByAppealId;

    private LocalDateTime revokeTime;
}
