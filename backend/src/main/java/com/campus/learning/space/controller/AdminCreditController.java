package com.campus.learning.space.controller;

import com.campus.learning.space.common.Result;
import com.campus.learning.space.dto.CreateCreditActionRequest;
import com.campus.learning.space.dto.ReviewCreditAppealRequest;
import com.campus.learning.space.service.CreditService;
import com.campus.learning.space.vo.CreditAppealVo;
import com.campus.learning.space.vo.CreditEventVo;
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
 * 管理端信用接口，仅 ADMIN 使用。
 */
@RestController
@RequestMapping("/api/admin/credits")
@RequiredArgsConstructor
public class AdminCreditController {

    private final CreditService creditService;

    /** 全部信用事件 */
    @GetMapping("/events")
    public Result<List<CreditEventVo>> events(@RequestParam(required = false) String keyword,
                                              @RequestParam(required = false) String eventType,
                                              @RequestParam(required = false) String actionStatus,
                                              @RequestParam(required = false) String appealStatus,
                                              @RequestParam(required = false) String startDate,
                                              @RequestParam(required = false) String endDate) {
        return Result.success(creditService.adminEvents(
                keyword, eventType, actionStatus, appealStatus, startDate, endDate));
    }

    /** 信用处置 */
    @PostMapping("/events/{id}/action")
    public Result<CreditEventVo> createAction(@PathVariable Long id,
                                              @Valid @RequestBody CreateCreditActionRequest request) {
        return Result.success("信用处置已记录", creditService.createAction(id, request));
    }

    /** 申诉列表 */
    @GetMapping("/appeals")
    public Result<List<CreditAppealVo>> appeals(@RequestParam(required = false) String status,
                                                @RequestParam(required = false) String keyword) {
        return Result.success(creditService.adminAppeals(status, keyword));
    }

    /** 审核申诉 */
    @PostMapping("/appeals/{id}/review")
    public Result<CreditAppealVo> review(@PathVariable Long id,
                                         @Valid @RequestBody ReviewCreditAppealRequest request) {
        return Result.success("申诉已处理", creditService.reviewAppeal(id, request));
    }
}
