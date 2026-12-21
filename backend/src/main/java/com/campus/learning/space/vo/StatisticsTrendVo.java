package com.campus.learning.space.vo;

import lombok.Data;

import java.util.List;

/**
 * 近 7 天业务趋势。
 */
@Data
public class StatisticsTrendVo {

    private List<String> dates;

    private List<Long> seatReservations;

    private List<Long> roomReservations;

    private List<Long> equipmentPickups;

    private List<Long> repairs;
}
