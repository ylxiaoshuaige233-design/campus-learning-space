package com.campus.learning.space.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 报修进度展示对象。
 */
@Data
public class RepairProgressVo {

    private Long id;

    private Long operatorId;

    private String operatorName;

    private String toStatus;

    private String statusText;

    private String remark;

    private LocalDateTime createdAt;
}
