package com.campus.learning.space.controller;

import com.campus.learning.space.common.Result;
import com.campus.learning.space.dto.ApplyEquipmentBorrowRequest;
import com.campus.learning.space.dto.ReturnEquipmentBorrowRequest;
import com.campus.learning.space.dto.ReviewEquipmentBorrowRequest;
import com.campus.learning.space.service.EquipmentBorrowService;
import com.campus.learning.space.vo.EquipmentBorrowVo;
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
 * 设备借用接口。
 * 学生 / 教师接口与管理员接口共用控制器，角色与归属校验在 Service 内完成。
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class EquipmentBorrowController {

    private final EquipmentBorrowService borrowService;

    // ---------------- 学生 / 教师 ----------------

    /** 提交借用申请 */
    @PostMapping("/equipments/{equipmentId}/borrow")
    public Result<EquipmentBorrowVo> apply(@PathVariable Long equipmentId,
                                           @Valid @RequestBody ApplyEquipmentBorrowRequest request) {
        return Result.success("借用申请已提交，等待管理员审核",
                borrowService.apply(equipmentId, request));
    }

    /** 我的借用记录 */
    @GetMapping("/equipment-borrows/my")
    public Result<List<EquipmentBorrowVo>> mine(@RequestParam(required = false) String status) {
        return Result.success(borrowService.listMine(status));
    }

    /** 取消本人待审核 / 待领取申请 */
    @PostMapping("/equipment-borrows/{id}/cancel")
    public Result<EquipmentBorrowVo> cancel(@PathVariable Long id) {
        return Result.success("借用申请已取消", borrowService.cancel(id));
    }

    // ---------------- 管理员 ----------------

    /** 管理端借用记录 */
    @GetMapping("/equipment-borrows")
    public Result<List<EquipmentBorrowVo>> list(@RequestParam(required = false) String status,
                                                @RequestParam(required = false) String keyword,
                                                @RequestParam(required = false) Boolean overdueOnly) {
        return Result.success(borrowService.listForAdmin(status, keyword, overdueOnly));
    }

    /** 借用记录详情：本人或管理员 */
    @GetMapping("/equipment-borrows/{id}")
    public Result<EquipmentBorrowVo> detail(@PathVariable Long id) {
        return Result.success(borrowService.detail(id));
    }

    /** 管理员审核 */
    @PostMapping("/equipment-borrows/{id}/review")
    public Result<EquipmentBorrowVo> review(@PathVariable Long id,
                                            @Valid @RequestBody ReviewEquipmentBorrowRequest request) {
        return Result.success("审核完成", borrowService.review(id, request));
    }

    /** 管理员领取登记 */
    @PostMapping("/equipment-borrows/{id}/pickup")
    public Result<EquipmentBorrowVo> pickup(@PathVariable Long id) {
        return Result.success("领取登记成功", borrowService.pickup(id));
    }

    /** 管理员归还验收 */
    @PostMapping("/equipment-borrows/{id}/return")
    public Result<EquipmentBorrowVo> returnEquipment(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) ReturnEquipmentBorrowRequest request) {
        return Result.success("归还验收成功", borrowService.returnEquipment(id, request));
    }
}
