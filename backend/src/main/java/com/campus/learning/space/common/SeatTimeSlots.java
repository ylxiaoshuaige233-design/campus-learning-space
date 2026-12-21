package com.campus.learning.space.common;

import com.campus.learning.space.exception.BusinessException;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 时间槽换算工具。
 *
 * 时间槽以当天 0 点为起点，每 slotMinutes 分钟一个槽；
 * slot_index = 从 0 点起的分钟数 / slotMinutes。
 * 预约起止时间必须对齐到槽边界，否则换算会产生歧义。
 */
public final class SeatTimeSlots {

    private SeatTimeSlots() {
    }

    /**
     * 把时间换算成槽序号；未对齐或带秒时返回业务错误。
     */
    public static int toSlot(LocalTime time, int slotMinutes) {
        int minutes = time.getHour() * 60 + time.getMinute();
        if (time.getSecond() != 0 || time.getNano() != 0 || minutes % slotMinutes != 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST,
                    "时间必须按 " + slotMinutes + " 分钟对齐，且不能包含秒");
        }
        return minutes / slotMinutes;
    }

    /**
     * 计算区间覆盖的槽序号列表 [start, end)。
     */
    public static List<Integer> rangeSlots(LocalTime start, LocalTime end, int slotMinutes) {
        int startSlot = toSlot(start, slotMinutes);
        int endSlot = toSlot(end, slotMinutes);
        if (endSlot <= startSlot) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "结束时间必须晚于开始时间");
        }
        List<Integer> slots = new ArrayList<>(endSlot - startSlot);
        for (int i = startSlot; i < endSlot; i++) {
            slots.add(i);
        }
        return slots;
    }

    /**
     * 当天覆盖的总槽数，用于按日期查询整天占用。
     */
    public static int slotsPerDay(int slotMinutes) {
        return 24 * 60 / slotMinutes;
    }
}
