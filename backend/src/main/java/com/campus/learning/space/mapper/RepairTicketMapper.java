package com.campus.learning.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.learning.space.entity.RepairTicket;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

/**
 * 报修工单 Mapper。状态变更全部使用带原状态的条件更新，防止并发重复流转。
 */
@Mapper
public interface RepairTicketMapper extends BaseMapper<RepairTicket> {

    /** 工单行锁，用于管理端状态流转 */
    @Select("SELECT * FROM repair_ticket WHERE id = #{id} FOR UPDATE")
    RepairTicket selectByIdForUpdate(@Param("id") Long id);

    /** 受理：PENDING → PROCESSING */
    @Update("""
            UPDATE repair_ticket
            SET status = 'PROCESSING', handler_id = #{handlerId}, updated_at = #{now}
            WHERE id = #{id} AND status = 'PENDING'
            """)
    int accept(@Param("id") Long id,
               @Param("handlerId") Long handlerId,
               @Param("now") LocalDateTime now);

    /** 追加进度时刷新更新时间，仅允许待受理 / 处理中 */
    @Update("""
            UPDATE repair_ticket
            SET updated_at = #{now}
            WHERE id = #{id} AND status IN ('PENDING', 'PROCESSING')
            """)
    int touch(@Param("id") Long id, @Param("now") LocalDateTime now);

    /** 完成：PROCESSING → DONE */
    @Update("""
            UPDATE repair_ticket
            SET status = 'DONE', updated_at = #{now}
            WHERE id = #{id} AND status = 'PROCESSING'
            """)
    int complete(@Param("id") Long id, @Param("now") LocalDateTime now);

    /** 关闭：DONE → CLOSED */
    @Update("""
            UPDATE repair_ticket
            SET status = 'CLOSED', updated_at = #{now}
            WHERE id = #{id} AND status = 'DONE'
            """)
    int close(@Param("id") Long id, @Param("now") LocalDateTime now);
}
