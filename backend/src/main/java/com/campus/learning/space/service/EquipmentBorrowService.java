package com.campus.learning.space.service;

import com.campus.learning.space.dto.ApplyEquipmentBorrowRequest;
import com.campus.learning.space.dto.ReturnEquipmentBorrowRequest;
import com.campus.learning.space.dto.ReviewEquipmentBorrowRequest;
import com.campus.learning.space.vo.EquipmentBorrowVo;

import java.util.List;

/**
 * 设备借用业务。
 *
 * 学生 / 教师：提交申请、取消、查看本人记录。
 * 管理员：审核、领取登记、归还验收、查询全部记录。
 * 所有涉及库存的操作在事务内完成，并写入 equipment_stock_log。
 */
public interface EquipmentBorrowService {

    /** 学生 / 教师提交借用申请 */
    EquipmentBorrowVo apply(Long equipmentId, ApplyEquipmentBorrowRequest request);

    /** 我的借用记录 */
    List<EquipmentBorrowVo> listMine(String status);

    /** 管理端借用记录 */
    List<EquipmentBorrowVo> listForAdmin(String status, String keyword, Boolean overdueOnly);

    /** 借用记录详情：本人或管理员 */
    EquipmentBorrowVo detail(Long id);

    /** 申请人取消 PENDING / APPROVED 记录 */
    EquipmentBorrowVo cancel(Long id);

    /** 管理员审核 */
    EquipmentBorrowVo review(Long id, ReviewEquipmentBorrowRequest request);

    /** 管理员领取登记 */
    EquipmentBorrowVo pickup(Long id);

    /** 管理员归还验收 */
    EquipmentBorrowVo returnEquipment(Long id, ReturnEquipmentBorrowRequest request);
}
