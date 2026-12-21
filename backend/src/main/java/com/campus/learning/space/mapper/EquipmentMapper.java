package com.campus.learning.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.learning.space.entity.Equipment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 设备台账数据访问。
 *
 * 所有库存变化都使用条件 UPDATE，并在 WHERE 中校验来源数量充足，
 * 影响行数为 0 表示并发冲突或库存不足，由业务层转成 409。
 */
@Mapper
public interface EquipmentMapper extends BaseMapper<Equipment> {

    @Select("SELECT * FROM equipment WHERE id = #{id} FOR UPDATE")
    Equipment selectByIdForUpdate(@Param("id") Long id);

    /** 审核通过：可用 → 锁定 */
    @Update("""
            UPDATE equipment
            SET available_qty = available_qty - #{qty},
                locked_qty = locked_qty + #{qty}
            WHERE id = #{id} AND status = 'OPEN' AND available_qty >= #{qty}
            """)
    int lockStock(@Param("id") Long id, @Param("qty") int qty);

    /** 取消待领取 / 超时未领取：锁定 → 可用 */
    @Update("""
            UPDATE equipment
            SET available_qty = available_qty + #{qty},
                locked_qty = locked_qty - #{qty}
            WHERE id = #{id} AND locked_qty >= #{qty}
            """)
    int releaseLock(@Param("id") Long id, @Param("qty") int qty);

    /** 领取：锁定 → 借出 */
    @Update("""
            UPDATE equipment
            SET locked_qty = locked_qty - #{qty},
                borrowed_qty = borrowed_qty + #{qty}
            WHERE id = #{id} AND locked_qty >= #{qty}
            """)
    int pickupStock(@Param("id") Long id, @Param("qty") int qty);

    /** 归还：借出 → 可用 */
    @Update("""
            UPDATE equipment
            SET borrowed_qty = borrowed_qty - #{qty},
                available_qty = available_qty + #{qty}
            WHERE id = #{id} AND borrowed_qty >= #{qty}
            """)
    int returnStock(@Param("id") Long id, @Param("qty") int qty);

    /** 库存调整：只调整总数与可用，减少时不能使可用为负或总数为 0 */
    @Update("""
            UPDATE equipment
            SET total_qty = total_qty + #{delta},
                available_qty = available_qty + #{delta}
            WHERE id = #{id}
              AND available_qty + #{delta} >= 0
              AND total_qty + #{delta} > 0
            """)
    int adjustStock(@Param("id") Long id, @Param("delta") int delta);
}
