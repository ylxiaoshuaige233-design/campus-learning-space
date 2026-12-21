package com.campus.learning.space.controller;

import com.campus.learning.space.common.Result;
import com.campus.learning.space.dto.SubmitCreditAppealRequest;
import com.campus.learning.space.service.CreditService;
import com.campus.learning.space.vo.CreditAppealVo;
import com.campus.learning.space.vo.CreditEventVo;
import com.campus.learning.space.vo.CreditSummaryVo;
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
 * 个人信用接口，仅学生和教师使用。
 */
@RestController
@RequestMapping("/api/credits")
@RequiredArgsConstructor
public class CreditController {

    private final CreditService creditService;

    /** 本人信用概览 */
    @GetMapping("/my/summary")
    public Result<CreditSummaryVo> summary() {
        return Result.success(creditService.summary());
    }

    /** 本人信用事件列表 */
    @GetMapping("/my/events")
    public Result<List<CreditEventVo>> myEvents(@RequestParam(required = false) String eventType) {
        return Result.success(creditService.myEvents(eventType));
    }

    /** 事件详情：本人或管理员 */
    @GetMapping("/events/{id}")
    public Result<CreditEventVo> detail(@PathVariable Long id) {
        return Result.success(creditService.eventDetail(id));
    }

    /** 提交一次信用申诉 */
    @PostMapping("/events/{id}/appeal")
    public Result<CreditAppealVo> appeal(@PathVariable Long id,
                                         @Valid @RequestBody SubmitCreditAppealRequest request) {
        return Result.success("申诉已提交，等待管理员处理",
                creditService.submitAppeal(id, request));
    }
}
