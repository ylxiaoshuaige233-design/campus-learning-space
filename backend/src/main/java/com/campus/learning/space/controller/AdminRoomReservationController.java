package com.campus.learning.space.controller;

import com.campus.learning.space.common.Result;
import com.campus.learning.space.dto.RoomReservationReviewRequest;
import com.campus.learning.space.service.RoomReservationService;
import com.campus.learning.space.vo.RoomOccupancyVo;
import com.campus.learning.space.vo.RoomReservationVo;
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
import java.util.List;

/**
 * 管理员端教室预约接口：列表、详情、审核与占用查看。
 */
@RestController
@RequestMapping("/api/admin/room-reservations")
@RequiredArgsConstructor
public class AdminRoomReservationController {

    private final RoomReservationService roomReservationService;

    /** 预约列表，待审核优先 */
    @GetMapping
    public Result<List<RoomReservationVo>> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Long roomId) {
        return Result.success(roomReservationService.adminList(status, date, roomId));
    }

    /** 指定日期的房间占用，只包含研讨室与教室 */
    @GetMapping("/occupancy")
    public Result<RoomOccupancyVo> occupancy(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Long buildingId,
            @RequestParam(required = false) Long roomId) {
        return Result.success(roomReservationService.occupancy(date, buildingId, roomId));
    }

    /** 预约详情 */
    @GetMapping("/{id}")
    public Result<RoomReservationVo> detail(@PathVariable Long id) {
        return Result.success(roomReservationService.adminDetail(id));
    }

    /** 审核通过或驳回；通过时在同一事务内写入房间占用 */
    @PostMapping("/{id}/review")
    public Result<RoomReservationVo> review(@PathVariable Long id,
                                            @Valid @RequestBody RoomReservationReviewRequest request) {
        return Result.success("审核完成", roomReservationService.review(id, request));
    }
}
