package com.campus.learning.space.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 设备借用记录展示对象。
 * 学生 / 教师只看本人记录；管理员列表与详情附带操作标记与库存流水。
 */
@Data
public class EquipmentBorrowVo {

    private Long id;

    private Long equipmentId;

    private String equipmentName;

    private String equipmentCategory;

    private String pickupLocation;

    private Long applicantId;

    private String applicantName;

    private String applicantUserNo;

    private Integer quantity;

    private String status;

    private String statusText;

    private Long reviewerId;

    private String reviewerName;

    private LocalDateTime reviewTime;

    private LocalDateTime lockExpireTime;

    private LocalDateTime pickupTime;

    private Long pickupAdminId;

    private String pickupAdminName;

    private LocalDateTime dueTime;

    private LocalDateTime returnTime;

    private Long returnAdminId;

    private String returnAdminName;

    private String returnRemark;

    private Integer overdueFlag;

    /** 已逾期：overdue_flag=1，或借用中且已超过应还时间 */
    private Boolean overdue;

    private Boolean canCancel;

    private Boolean canReview;

    private Boolean canPickup;

    private Boolean canReturn;

    /** 管理员详情返回库存流水 */
    private List<EquipmentStockLogVo> stockLogs;
}
