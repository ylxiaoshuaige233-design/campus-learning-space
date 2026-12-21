package com.campus.learning.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.learning.space.entity.EquipmentStockLog;
import com.campus.learning.space.vo.EquipmentStockLogVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 设备库存流水数据访问。流水只插入，不更新、不删除。
 */
@Mapper
public interface EquipmentStockLogMapper extends BaseMapper<EquipmentStockLog> {

    @Select("""
            SELECT l.id, l.equipment_id, l.borrow_id, l.change_type, l.quantity,
                   l.available_after, l.locked_after, l.borrowed_after, l.repairing_after,
                   l.operator_id, u.real_name AS operator_name, l.created_at
            FROM equipment_stock_log l
            INNER JOIN sys_user u ON u.id = l.operator_id
            WHERE l.borrow_id = #{borrowId}
            ORDER BY l.id ASC
            """)
    List<EquipmentStockLogVo> selectByBorrowId(@Param("borrowId") Long borrowId);

    @Select("""
            SELECT l.id, l.equipment_id, l.borrow_id, l.change_type, l.quantity,
                   l.available_after, l.locked_after, l.borrowed_after, l.repairing_after,
                   l.operator_id, u.real_name AS operator_name, l.created_at
            FROM equipment_stock_log l
            INNER JOIN sys_user u ON u.id = l.operator_id
            WHERE l.equipment_id = #{equipmentId}
            ORDER BY l.id DESC
            LIMIT #{limit}
            """)
    List<EquipmentStockLogVo> selectByEquipmentId(@Param("equipmentId") Long equipmentId,
                                                  @Param("limit") int limit);
}
