package com.campus.learning.space.controller;

import com.campus.learning.space.common.Result;
import com.campus.learning.space.dto.RepairActionRequest;
import com.campus.learning.space.dto.RepairNoteRequest;
import com.campus.learning.space.service.RepairService;
import com.campus.learning.space.vo.RepairStatsVo;
import com.campus.learning.space.vo.RepairTicketVo;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理员报修管理接口。
 */
@RestController
@RequestMapping("/api/admin/repairs")
@RequiredArgsConstructor
public class AdminRepairController {

    private final RepairService repairService;

    /** 全部工单，可按状态、类型、报修人、日期筛选 */
    @GetMapping
    public Result<List<RepairTicketVo>> list(@RequestParam(required = false) String status,
                                             @RequestParam(required = false) String targetType,
                                             @RequestParam(required = false) String keyword,
                                             @RequestParam(required = false) String startDate,
                                             @RequestParam(required = false) String endDate) {
        return Result.success(repairService.adminTickets(status, targetType, keyword, startDate, endDate));
    }

    /** 当前筛选范围内的状态计数 */
    @GetMapping("/stats")
    public Result<RepairStatsVo> stats(@RequestParam(required = false) String targetType,
                                       @RequestParam(required = false) String keyword,
                                       @RequestParam(required = false) String startDate,
                                       @RequestParam(required = false) String endDate) {
        return Result.success(repairService.adminStats(targetType, keyword, startDate, endDate));
    }

    /** 受理工单：PENDING → PROCESSING */
    @PostMapping("/{id}/accept")
    public Result<RepairTicketVo> accept(@PathVariable Long id,
                                         @Valid @RequestBody(required = false) RepairActionRequest request) {
        return Result.success("工单已受理", repairService.accept(id, request));
    }

    /** 追加处理说明，状态不变 */
    @PostMapping("/{id}/notes")
    public Result<RepairTicketVo> addNote(@PathVariable Long id,
                                          @Valid @RequestBody RepairNoteRequest request) {
        return Result.success("处理说明已追加", repairService.addNote(id, request));
    }

    /** 完成维修：PROCESSING → DONE */
    @PostMapping("/{id}/complete")
    public Result<RepairTicketVo> complete(@PathVariable Long id,
                                           @Valid @RequestBody(required = false) RepairActionRequest request) {
        return Result.success("维修已完成", repairService.complete(id, request));
    }

    /** 关闭工单：DONE → CLOSED */
    @PostMapping("/{id}/close")
    public Result<RepairTicketVo> close(@PathVariable Long id,
                                        @Valid @RequestBody(required = false) RepairActionRequest request) {
        return Result.success("工单已关闭", repairService.close(id, request));
    }
}
