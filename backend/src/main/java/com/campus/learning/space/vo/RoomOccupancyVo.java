package com.campus.learning.space.vo;

import lombok.Data;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 指定日期的房间占用视图。
 * 只包含 SEMINAR / CLASSROOM 房间，时间窗口固定 08:00–22:00。
 */
@Data
public class RoomOccupancyVo {

    private LocalDate date;

    private Integer slotMinutes;

    private Integer openSlot;

    private Integer closeSlot;

    private String openTime;

    private String closeTime;

    private List<RoomItem> rooms = new ArrayList<>();

    /** 单个房间及其当天已占用槽 */
    @Data
    public static class RoomItem {

        private RoomVo room;

        private List<SlotItem> slots = new ArrayList<>();
    }

    /** 一个已占用时间槽 */
    @Data
    public static class SlotItem {

        private Integer slotIndex;

        private String startTime;

        private String endTime;

        private String sourceType;

        private String sourceLabel;
    }

    /** Mapper 查询占用槽的扁平行，由 Service 按房间分组 */
    @Data
    public static class OccupiedSlotRow {

        private Long roomId;

        private Integer slotIndex;

        private String sourceType;

        private String sourceLabel;
    }
}
