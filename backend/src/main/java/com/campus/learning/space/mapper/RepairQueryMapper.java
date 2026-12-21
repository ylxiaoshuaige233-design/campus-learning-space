package com.campus.learning.space.mapper;

import com.campus.learning.space.vo.RepairProgressVo;
import com.campus.learning.space.vo.RepairStatusCountVo;
import com.campus.learning.space.vo.RepairTargetVo;
import com.campus.learning.space.vo.RepairTicketVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 报修模块只读联表查询：工单列表、详情、状态统计、进度与目标摘要。
 */
@Mapper
public interface RepairQueryMapper {

    @Select("""
            <script>
            SELECT t.id, t.reporter_id, t.target_type, t.target_id, t.quantity, t.description,
                   t.status, t.handler_id, t.result_feedback, t.pause_resource,
                   t.created_at, t.updated_at,
                   u.real_name AS reporter_name, u.user_no AS reporter_user_no,
                   h.real_name AS handler_name
            FROM repair_ticket t
            INNER JOIN sys_user u ON u.id = t.reporter_id
            LEFT JOIN sys_user h ON h.id = t.handler_id
            WHERE 1 = 1
            <if test="userId != null">
              AND t.reporter_id = #{userId}
            </if>
            <if test="status != null and status != ''">
              AND t.status = #{status}
            </if>
            <if test="targetType != null and targetType != ''">
              AND t.target_type = #{targetType}
            </if>
            <if test="keyword != null and keyword != ''">
              AND (u.real_name LIKE CONCAT('%', #{keyword}, '%')
                   OR u.user_no LIKE CONCAT('%', #{keyword}, '%'))
            </if>
            <if test="startDate != null and startDate != ''">
              AND t.created_at &gt;= CONCAT(#{startDate}, ' 00:00:00')
            </if>
            <if test="endDate != null and endDate != ''">
              AND t.created_at &lt; DATE_ADD(CONCAT(#{endDate}, ' 00:00:00'), INTERVAL 1 DAY)
            </if>
            ORDER BY t.created_at DESC, t.id DESC
            </script>
            """)
    List<RepairTicketVo> selectTickets(@Param("userId") Long userId,
                                       @Param("status") String status,
                                       @Param("targetType") String targetType,
                                       @Param("keyword") String keyword,
                                       @Param("startDate") String startDate,
                                       @Param("endDate") String endDate);

    @Select("""
            SELECT t.id, t.reporter_id, t.target_type, t.target_id, t.quantity, t.description,
                   t.status, t.handler_id, t.result_feedback, t.pause_resource,
                   t.created_at, t.updated_at,
                   u.real_name AS reporter_name, u.user_no AS reporter_user_no,
                   h.real_name AS handler_name
            FROM repair_ticket t
            INNER JOIN sys_user u ON u.id = t.reporter_id
            LEFT JOIN sys_user h ON h.id = t.handler_id
            WHERE t.id = #{id}
            """)
    RepairTicketVo selectTicketById(@Param("id") Long id);

    @Select("""
            <script>
            SELECT t.status AS status, COUNT(*) AS total
            FROM repair_ticket t
            INNER JOIN sys_user u ON u.id = t.reporter_id
            WHERE 1 = 1
            <if test="targetType != null and targetType != ''">
              AND t.target_type = #{targetType}
            </if>
            <if test="keyword != null and keyword != ''">
              AND (u.real_name LIKE CONCAT('%', #{keyword}, '%')
                   OR u.user_no LIKE CONCAT('%', #{keyword}, '%'))
            </if>
            <if test="startDate != null and startDate != ''">
              AND t.created_at &gt;= CONCAT(#{startDate}, ' 00:00:00')
            </if>
            <if test="endDate != null and endDate != ''">
              AND t.created_at &lt; DATE_ADD(CONCAT(#{endDate}, ' 00:00:00'), INTERVAL 1 DAY)
            </if>
            GROUP BY t.status
            </script>
            """)
    List<RepairStatusCountVo> selectStatusCounts(@Param("targetType") String targetType,
                                                 @Param("keyword") String keyword,
                                                 @Param("startDate") String startDate,
                                                 @Param("endDate") String endDate);

    @Select("""
            SELECT p.id, p.operator_id, p.to_status, p.remark, p.created_at,
                   u.real_name AS operator_name
            FROM repair_progress p
            INNER JOIN sys_user u ON u.id = p.operator_id
            WHERE p.ticket_id = #{ticketId}
            ORDER BY p.created_at ASC, p.id ASC
            """)
    List<RepairProgressVo> selectProgress(@Param("ticketId") Long ticketId);

    @Select("""
            <script>
            SELECT r.id, r.room_name, r.room_type, b.name AS building_name
            FROM room r
            INNER JOIN building b ON b.id = r.building_id
            WHERE r.id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    List<RepairTargetVo> selectRooms(@Param("ids") List<Long> ids);

    @Select("""
            <script>
            SELECT s.id, s.seat_label, r.room_name, b.name AS building_name
            FROM seat s
            INNER JOIN room r ON r.id = s.room_id
            INNER JOIN building b ON b.id = r.building_id
            WHERE s.id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    List<RepairTargetVo> selectSeats(@Param("ids") List<Long> ids);

    @Select("""
            <script>
            SELECT e.id, e.name AS equipment_name, e.total_qty
            FROM equipment e
            WHERE e.id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    List<RepairTargetVo> selectEquipments(@Param("ids") List<Long> ids);
}
