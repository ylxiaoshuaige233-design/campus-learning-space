package com.campus.learning.space.controller;

import com.campus.learning.space.common.Result;
import com.campus.learning.space.dto.AdjustEquipmentStockRequest;
import com.campus.learning.space.dto.CreateEquipmentRequest;
import com.campus.learning.space.dto.UpdateEquipmentRequest;
import com.campus.learning.space.service.EquipmentService;
import com.campus.learning.space.vo.EquipmentVo;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 设备台账接口。
 * 设备目录对所有登录用户开放；新增、编辑、库存调整仅管理员。
 */
@RestController
@RequestMapping("/api/equipments")
@RequiredArgsConstructor
public class EquipmentController {

    private final EquipmentService equipmentService;

    /** 设备目录 / 台账，支持分类、状态、关键词筛选 */
    @GetMapping
    public Result<List<EquipmentVo>> list(@RequestParam(required = false) String category,
                                          @RequestParam(required = false) String status,
                                          @RequestParam(required = false) String keyword) {
        return Result.success(equipmentService.list(category, status, keyword));
    }

    /** 管理员新增设备 */
    @PostMapping
    public Result<EquipmentVo> create(@Valid @RequestBody CreateEquipmentRequest request) {
        return Result.success("设备已新增", equipmentService.create(request));
    }

    /** 管理员编辑设备基础信息与启停状态 */
    @PutMapping("/{id}")
    public Result<EquipmentVo> update(@PathVariable Long id,
                                      @Valid @RequestBody UpdateEquipmentRequest request) {
        return Result.success("设备已更新", equipmentService.update(id, request));
    }

    /** 管理员库存调整 */
    @PostMapping("/{id}/stock-adjust")
    public Result<EquipmentVo> adjustStock(@PathVariable Long id,
                                           @Valid @RequestBody AdjustEquipmentStockRequest request) {
        return Result.success("库存已调整", equipmentService.adjustStock(id, request));
    }
}
