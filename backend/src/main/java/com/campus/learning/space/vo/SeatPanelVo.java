package com.campus.learning.space.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * 选座面板：一个房间在某日期某时段的座位图。
 */
@Data
public class SeatPanelVo {

    private RoomVo room;

    private LocalDate date;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime startTime;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime endTime;

    /** 时间槽粒度（分钟），供前端生成时间选项 */
    private Integer slotMinutes;

    /** 座位的最大行号与列号，前端按此渲染网格 */
    private Integer maxRow;

    private Integer maxCol;

    private List<SeatVo> seats;
}
