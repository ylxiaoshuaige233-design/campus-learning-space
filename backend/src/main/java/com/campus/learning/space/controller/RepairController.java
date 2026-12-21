package com.campus.learning.space.controller;

import com.campus.learning.space.common.Result;
import com.campus.learning.space.dto.CreateRepairRequest;
import com.campus.learning.space.service.RepairService;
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
 * 个人报修接口，仅学生和教师使用；详情允许本人或管理员查看。
 */
@RestController
@RequestMapping("/api/repairs")
@RequiredArgsConstructor
public class RepairController {

    private final RepairService repairService;

    /** 提交报修 */
    @PostMapping
    public Result<RepairTicketVo> create(@Valid @RequestBody CreateRepairRequest request) {
        return Result.success("报修已提交", repairService.create(request));
    }

    /** 本人报修列表 */
    @GetMapping("/my")
    public Result<List<RepairTicketVo>> myTickets(@RequestParam(required = false) String status,
                                                  @RequestParam(required = false) String targetType) {
        return Result.success(repairService.myTickets(status, targetType));
    }

    /** 报修详情：本人或管理员 */
    @GetMapping("/{id}")
    public Result<RepairTicketVo> detail(@PathVariable Long id) {
        return Result.success(repairService.detail(id));
    }
}
