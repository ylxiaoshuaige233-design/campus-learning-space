package com.campus.learning.space.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 报修工单展示对象。
 */
@Data
public class RepairTicketVo {

    private Long id;

    private Long reporterId;

    private String reporterName;

    private String reporterUserNo;

    /** ROOM / SEAT / EQUIPMENT */
    private String targetType;

    private String targetTypeText;

    private Long targetId;

    private Integer quantity;

    private String description;

    /** PENDING / PROCESSING / DONE / CLOSED */
    private String status;

    private String statusText;

    private Long handlerId;

    private String handlerName;

    private String resultFeedback;

    private Integer pauseResource;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    /** 目标摘要 */
    private String targetLabel;

    private String buildingName;

    private String roomName;

    private String seatLabel;

    private String equipmentName;

    /** 详情返回的进度时间线 */
    private List<RepairProgressVo> progressList;
}
