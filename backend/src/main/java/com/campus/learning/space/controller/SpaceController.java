package com.campus.learning.space.controller;

import com.campus.learning.space.common.Result;
import com.campus.learning.space.service.SpaceService;
import com.campus.learning.space.vo.BuildingVo;
import com.campus.learning.space.vo.RoomVo;
import com.campus.learning.space.vo.SeatPanelVo;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * 空间资源查询接口：楼栋、房间、座位。需要登录后访问。
 */
@RestController
@RequestMapping("/api/spaces")
@RequiredArgsConstructor
public class SpaceController {

    private final SpaceService spaceService;

    /** 开放楼栋列表 */
    @GetMapping("/buildings")
    public Result<List<BuildingVo>> listBuildings() {
        return Result.success(spaceService.listBuildings());
    }

    /** 楼栋详情 */
    @GetMapping("/buildings/{id}")
    public Result<BuildingVo> getBuilding(@PathVariable Long id) {
        return Result.success(spaceService.getBuilding(id));
    }

    /** 房间列表，可按楼栋、状态、类型筛选 */
    @GetMapping("/rooms")
    public Result<List<RoomVo>> listRooms(
            @RequestParam(required = false) Long buildingId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String roomType) {
        return Result.success(spaceService.listRooms(buildingId, status, roomType));
    }

    /**
     * 座位面板。roomId 必填；date/startTime/endTime 可选，
     * 同时给出时按该时段真实占用计算可用状态。
     */
    @GetMapping("/seats")
    public Result<SeatPanelVo> seatPanel(
            @RequestParam Long roomId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) @DateTimeFormat(pattern = "HH:mm") LocalTime startTime,
            @RequestParam(required = false) @DateTimeFormat(pattern = "HH:mm") LocalTime endTime) {
        return Result.success(spaceService.getSeatPanel(roomId, date, startTime, endTime));
    }
}
