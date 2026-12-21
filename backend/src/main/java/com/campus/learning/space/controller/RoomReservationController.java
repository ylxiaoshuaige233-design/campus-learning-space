package com.campus.learning.space.controller;

import com.campus.learning.space.common.Result;
import com.campus.learning.space.dto.CreateRoomReservationRequest;
import com.campus.learning.space.service.RoomReservationService;
import com.campus.learning.space.vo.RoomReservationVo;
import com.campus.learning.space.vo.RoomVo;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * 教师端教室预约接口。
 * 申请人只从 JWT 获取，不接受前端传入 applicantId。
 */
@RestController
@RequestMapping("/api/room-reservations")
@RequiredArgsConstructor
public class RoomReservationController {

    private final RoomReservationService roomReservationService;

    /** 查询开放房间；给出日期与时段时只返回该时段无占用的房间 */
    @GetMapping("/available-rooms")
    public Result<List<RoomVo>> availableRooms(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate reserveDate,
            @RequestParam(required = false) @DateTimeFormat(pattern = "HH:mm") LocalTime startTime,
            @RequestParam(required = false) @DateTimeFormat(pattern = "HH:mm") LocalTime endTime,
            @RequestParam(required = false) Integer peopleCount,
            @RequestParam(required = false) Long buildingId,
            @RequestParam(required = false) String roomType,
            @RequestParam(required = false) String keyword) {
        return Result.success(roomReservationService.availableRooms(
                reserveDate, startTime, endTime, peopleCount, buildingId, roomType, keyword));
    }

    /** 提交教室预约申请，写入待审核，不占用房间 */
    @PostMapping
    public Result<RoomReservationVo> create(@Valid @RequestBody CreateRoomReservationRequest request) {
        return Result.success("申请已提交，等待管理员审核", roomReservationService.create(request));
    }

    /** 本人预约记录 */
    @GetMapping("/my")
    public Result<List<RoomReservationVo>> listMine(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return Result.success(roomReservationService.listMine(status, date));
    }

    /** 取消本人预约 */
    @PostMapping("/{id}/cancel")
    public Result<RoomReservationVo> cancel(@PathVariable Long id) {
        return Result.success("已取消预约", roomReservationService.cancel(id));
    }
}
