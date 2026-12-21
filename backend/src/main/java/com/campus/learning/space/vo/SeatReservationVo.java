package com.campus.learning.space.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 座位预约展示对象。包含座位、房间、楼栋的名称，前端无需二次查询。
 */
@Data
public class SeatReservationVo {

    private Long id;

    private Long userId;

    private Long seatId;

    private String seatLabel;

    private Integer rowNo;

    private Integer colNo;

    private Long roomId;

    private String roomName;

    private Long buildingId;

    private String buildingName;

    private LocalDate reserveDate;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime startTime;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime endTime;

    private String status;

    /** 状态中文名，直接用于页面展示 */
    private String statusText;

    private LocalDateTime checkinDeadline;

    private LocalDateTime checkinTime;

    private LocalDateTime leaveStart;

    private LocalDateTime leaveDeadline;

    private LocalDateTime actualEndTime;

    private String releaseReason;

    private Integer lockVersion;

    private LocalDateTime createdAt;
}
