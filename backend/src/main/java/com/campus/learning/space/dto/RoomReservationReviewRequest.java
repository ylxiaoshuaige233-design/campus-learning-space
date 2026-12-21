package com.campus.learning.space.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员审核教室预约。
 * approved=true 表示通过，false 表示驳回；驳回时 rejectReason 必填。
 */
@Data
public class RoomReservationReviewRequest {

    @NotNull(message = "审核结果不能为空")
    private Boolean approved;

    @Size(max = 255, message = "驳回原因不能超过 255 字")
    private String rejectReason;
}
