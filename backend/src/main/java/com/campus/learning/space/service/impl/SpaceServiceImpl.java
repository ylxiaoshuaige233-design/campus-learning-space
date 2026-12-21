package com.campus.learning.space.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.learning.space.common.ResultCode;
import com.campus.learning.space.common.SeatTimeSlots;
import com.campus.learning.space.entity.Building;
import com.campus.learning.space.entity.Room;
import com.campus.learning.space.entity.Seat;
import com.campus.learning.space.entity.SeatOccupation;
import com.campus.learning.space.exception.BusinessException;
import com.campus.learning.space.mapper.BuildingMapper;
import com.campus.learning.space.mapper.RoomMapper;
import com.campus.learning.space.mapper.SeatMapper;
import com.campus.learning.space.mapper.SeatOccupationMapper;
import com.campus.learning.space.service.SeatRuleService;
import com.campus.learning.space.service.SpaceService;
import com.campus.learning.space.vo.BuildingVo;
import com.campus.learning.space.vo.RoomVo;
import com.campus.learning.space.vo.SeatPanelVo;
import com.campus.learning.space.vo.SeatRuleVo;
import com.campus.learning.space.vo.SeatVo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 空间资源查询实现。
 * 座位可用状态完全来自 seat、room、building 状态与 seat_occupation 的真实占用行。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SpaceServiceImpl implements SpaceService {

    private static final String BUILDING_ENABLED = "ENABLED";
    private static final String ROOM_OPEN = "OPEN";
    private static final String SEAT_OPEN = "OPEN";
    private static final String ROOM_TYPE_STUDY = "STUDY";

    private final BuildingMapper buildingMapper;
    private final RoomMapper roomMapper;
    private final SeatMapper seatMapper;
    private final SeatOccupationMapper seatOccupationMapper;
    private final SeatRuleService seatRuleService;

    @Override
    public List<BuildingVo> listBuildings() {
        List<Building> buildings = buildingMapper.selectList(
                Wrappers.<Building>lambdaQuery()
                        .eq(Building::getStatus, BUILDING_ENABLED)
                        .orderByAsc(Building::getId));
        if (buildings.isEmpty()) {
            return Collections.emptyList();
        }

        List<Long> ids = buildings.stream().map(Building::getId).toList();
        Map<Long, Long> studyCounts = roomMapper.selectList(
                        Wrappers.<Room>lambdaQuery()
                                .in(Room::getBuildingId, ids)
                                .eq(Room::getRoomType, ROOM_TYPE_STUDY)
                                .eq(Room::getStatus, ROOM_OPEN))
                .stream()
                .collect(Collectors.groupingBy(Room::getBuildingId, Collectors.counting()));

        return buildings.stream().map(b -> {
            BuildingVo vo = toBuildingVo(b);
            vo.setStudyRoomCount(studyCounts.getOrDefault(b.getId(), 0L));
            return vo;
        }).toList();
    }

    @Override
    public BuildingVo getBuilding(Long id) {
        Building building = buildingMapper.selectById(id);
        if (building == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "楼栋不存在");
        }
        BuildingVo vo = toBuildingVo(building);
        vo.setStudyRoomCount(roomMapper.selectCount(
                Wrappers.<Room>lambdaQuery()
                        .eq(Room::getBuildingId, id)
                        .eq(Room::getRoomType, ROOM_TYPE_STUDY)
                        .eq(Room::getStatus, ROOM_OPEN)));
        return vo;
    }

    @Override
    public List<RoomVo> listRooms(Long buildingId, String status, String roomType) {
        if (buildingId != null && buildingMapper.selectById(buildingId) == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "楼栋不存在");
        }

        List<Room> rooms = roomMapper.selectList(
                Wrappers.<Room>lambdaQuery()
                        .eq(buildingId != null, Room::getBuildingId, buildingId)
                        .eq(status != null && !status.isBlank(), Room::getStatus, status)
                        .eq(roomType != null && !roomType.isBlank(), Room::getRoomType, roomType)
                        .orderByAsc(Room::getBuildingId)
                        .orderByAsc(Room::getFloorNo)
                        .orderByAsc(Room::getId));
        if (rooms.isEmpty()) {
            return Collections.emptyList();
        }

        Set<Long> buildingIds = rooms.stream().map(Room::getBuildingId).collect(Collectors.toSet());
        Map<Long, String> buildingNames = buildingMapper.selectBatchIds(buildingIds).stream()
                .collect(Collectors.toMap(Building::getId, Building::getName));
        return rooms.stream().map(r -> toRoomVo(r, buildingNames.get(r.getBuildingId()))).toList();
    }

    @Override
    public SeatPanelVo getSeatPanel(Long roomId, LocalDate date, LocalTime startTime, LocalTime endTime) {
        if (date == null && (startTime != null || endTime != null)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "指定时间段时必须同时指定日期");
        }
        if ((startTime == null) != (endTime == null)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "开始时间和结束时间必须同时指定");
        }

        Room room = roomMapper.selectById(roomId);
        if (room == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "房间不存在");
        }
        Building building = buildingMapper.selectById(room.getBuildingId());

        SeatRuleVo rules = seatRuleService.current();
        int slotMinutes = rules.getSlotMinutes();

        List<Seat> seats = seatMapper.selectList(
                Wrappers.<Seat>lambdaQuery()
                        .eq(Seat::getRoomId, roomId)
                        .orderByAsc(Seat::getRowNo)
                        .orderByAsc(Seat::getColNo));
        if (seats.isEmpty()) {
            SeatPanelVo empty = new SeatPanelVo();
            empty.setRoom(toRoomVo(room, building == null ? null : building.getName()));
            empty.setDate(date);
            empty.setStartTime(startTime);
            empty.setEndTime(endTime);
            empty.setSlotMinutes(slotMinutes);
            empty.setMaxRow(0);
            empty.setMaxCol(0);
            empty.setSeats(Collections.emptyList());
            return empty;
        }

        Map<Long, Integer> occupiedCounts = Collections.emptyMap();
        if (date != null) {
            int startSlot;
            int endSlot;
            if (startTime == null) {
                startSlot = 0;
                endSlot = SeatTimeSlots.slotsPerDay(slotMinutes);
            } else {
                startSlot = SeatTimeSlots.toSlot(startTime, slotMinutes);
                endSlot = SeatTimeSlots.toSlot(endTime, slotMinutes);
                if (endSlot <= startSlot) {
                    throw new BusinessException(ResultCode.BAD_REQUEST, "结束时间必须晚于开始时间");
                }
            }
            List<Long> seatIds = seats.stream().map(Seat::getId).toList();
            List<SeatOccupation> occupations = seatOccupationMapper.selectList(
                    Wrappers.<SeatOccupation>lambdaQuery()
                            .in(SeatOccupation::getSeatId, seatIds)
                            .eq(SeatOccupation::getOccupyDate, date)
                            .ge(SeatOccupation::getSlotIndex, startSlot)
                            .lt(SeatOccupation::getSlotIndex, endSlot));
            occupiedCounts = occupations.stream()
                    .collect(Collectors.groupingBy(SeatOccupation::getSeatId, Collectors.summingInt(o -> 1)));
        }

        boolean resourceDisabled = building == null
                || !BUILDING_ENABLED.equals(building.getStatus())
                || !ROOM_OPEN.equals(room.getStatus());

        Map<Long, Integer> finalOccupied = occupiedCounts;
        List<SeatVo> seatVos = new ArrayList<>(seats.size());
        int maxRow = 0;
        int maxCol = 0;
        for (Seat seat : seats) {
            SeatVo vo = new SeatVo();
            vo.setId(seat.getId());
            vo.setSeatLabel(seat.getSeatLabel());
            vo.setRowNo(seat.getRowNo());
            vo.setColNo(seat.getColNo());
            vo.setRawStatus(seat.getStatus());

            if (resourceDisabled || !SEAT_OPEN.equals(seat.getStatus())) {
                vo.setStatus("DISABLED");
            } else if (finalOccupied.getOrDefault(seat.getId(), 0) > 0) {
                vo.setStatus("OCCUPIED");
            } else {
                vo.setStatus("AVAILABLE");
            }
            seatVos.add(vo);
            maxRow = Math.max(maxRow, seat.getRowNo());
            maxCol = Math.max(maxCol, seat.getColNo());
        }

        SeatPanelVo panel = new SeatPanelVo();
        panel.setRoom(toRoomVo(room, building == null ? null : building.getName()));
        panel.setDate(date);
        panel.setStartTime(startTime);
        panel.setEndTime(endTime);
        panel.setSlotMinutes(slotMinutes);
        panel.setMaxRow(maxRow);
        panel.setMaxCol(maxCol);
        panel.setSeats(seatVos);
        return panel;
    }

    private BuildingVo toBuildingVo(Building building) {
        BuildingVo vo = new BuildingVo();
        vo.setId(building.getId());
        vo.setName(building.getName());
        vo.setStatus(building.getStatus());
        return vo;
    }

    private RoomVo toRoomVo(Room room, String buildingName) {
        RoomVo vo = new RoomVo();
        vo.setId(room.getId());
        vo.setBuildingId(room.getBuildingId());
        vo.setBuildingName(buildingName);
        vo.setRoomName(room.getRoomName());
        vo.setFloorNo(room.getFloorNo());
        vo.setRoomType(room.getRoomType());
        vo.setCapacity(room.getCapacity());
        vo.setEquipmentDesc(room.getEquipmentDesc());
        vo.setStatus(room.getStatus());
        return vo;
    }
}
