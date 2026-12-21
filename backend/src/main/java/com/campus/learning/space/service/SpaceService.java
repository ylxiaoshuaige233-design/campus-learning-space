package com.campus.learning.space.service;

import com.campus.learning.space.vo.BuildingVo;
import com.campus.learning.space.vo.RoomVo;
import com.campus.learning.space.vo.SeatPanelVo;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * 空间资源查询：楼栋、房间、座位。
 */
public interface SpaceService {

    List<BuildingVo> listBuildings();

    BuildingVo getBuilding(Long id);

    List<RoomVo> listRooms(Long buildingId, String status, String roomType);

    /**
     * 座位面板。date 为空时只返回座位自身状态；
     * date 非空时按该日期的占用计算，startTime/endTime 同时为空表示整天。
     */
    SeatPanelVo getSeatPanel(Long roomId, LocalDate date, LocalTime startTime, LocalTime endTime);
}
