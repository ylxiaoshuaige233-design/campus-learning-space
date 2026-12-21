package com.campus.learning.space.controller;

import com.campus.learning.space.common.Result;
import com.campus.learning.space.dto.SeatReserveRequest;
import com.campus.learning.space.service.SeatReservationService;
import com.campus.learning.space.vo.SeatReservationVo;
import com.campus.learning.space.vo.SeatRuleVo;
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
 * 座位预约接口。所有操作只针对当前登录用户，userId 不从前端接收。
 */
@RestController
@RequestMapping("/api/seat-reservations")
@RequiredArgsConstructor
public class SeatReservationController {

    private final SeatReservationService seatReservationService;

    /** 当前生效的预约规则（供前端生成日期与时间选项） */
    @GetMapping("/rules")
    public Result<SeatRuleVo> rules() {
        return Result.success(seatReservationService.rules());
    }

    /** 提交预约 */
    @PostMapping
    public Result<SeatReservationVo> create(@Valid @RequestBody SeatReserveRequest request) {
        return Result.success("预约成功", seatReservationService.create(request));
    }

    /** 我的预约，可按日期、状态筛选 */
    @GetMapping
    public Result<List<SeatReservationVo>> listMine(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) String status) {
        return Result.success(seatReservationService.listMine(date, status));
    }

    /** 我的预约详情，非本人返回 404 */
    @GetMapping("/{id}")
    public Result<SeatReservationVo> detail(@PathVariable Long id) {
        return Result.success(seatReservationService.detail(id));
    }

    /** 取消本人预约 */
    @PostMapping("/{id}/cancel")
    public Result<SeatReservationVo> cancel(@PathVariable Long id) {
        return Result.success("已取消预约", seatReservationService.cancel(id));
    }

    /** 到场签到：预约开始时间至签到期限内有效 */
    @PostMapping("/{id}/check-in")
    public Result<SeatReservationVo> checkIn(@PathVariable Long id) {
        return Result.success("签到成功", seatReservationService.checkIn(id));
    }

    /** 暂离：座位与个人时段占用继续保留 */
    @PostMapping("/{id}/leave")
    public Result<SeatReservationVo> leave(@PathVariable Long id) {
        return Result.success("已暂离，座位继续为你保留", seatReservationService.leave(id));
    }

    /** 暂离后返回座位 */
    @PostMapping("/{id}/return")
    public Result<SeatReservationVo> returnSeat(@PathVariable Long id) {
        return Result.success("已返回座位", seatReservationService.returnSeat(id));
    }

    /** 提前结束：释放结束时间之后不再需要的占用 */
    @PostMapping("/{id}/finish")
    public Result<SeatReservationVo> finish(@PathVariable Long id) {
        return Result.success("预约已结束", seatReservationService.finish(id));
    }
}
