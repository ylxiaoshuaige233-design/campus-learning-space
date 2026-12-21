package com.campus.learning.space.service;

import com.campus.learning.space.dto.AdjustEquipmentStockRequest;
import com.campus.learning.space.dto.CreateEquipmentRequest;
import com.campus.learning.space.dto.UpdateEquipmentRequest;
import com.campus.learning.space.vo.EquipmentVo;

import java.util.List;

/**
 * 设备台账业务。管理员维护设备与库存，学生/教师只读设备目录。
 */
public interface EquipmentService {

    /** 设备目录 / 台账，支持分类、状态、关键词筛选 */
    List<EquipmentVo> list(String category, String status, String keyword);

    /** 管理员新增设备 */
    EquipmentVo create(CreateEquipmentRequest request);

    /** 管理员编辑设备基础信息与启停状态 */
    EquipmentVo update(Long id, UpdateEquipmentRequest request);

    /** 管理员库存调整，delta 为增减数量 */
    EquipmentVo adjustStock(Long id, AdjustEquipmentStockRequest request);
}
