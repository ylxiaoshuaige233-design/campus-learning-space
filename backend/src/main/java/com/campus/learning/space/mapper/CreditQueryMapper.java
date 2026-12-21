package com.campus.learning.space.mapper;

import com.campus.learning.space.entity.CreditAction;
import com.campus.learning.space.entity.CreditEvent;
import com.campus.learning.space.vo.CreditAppealVo;
import com.campus.learning.space.vo.CreditEventVo;
import com.campus.learning.space.vo.CreditSourceVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 信用模块只读联表查询。
 *
 * 不修改既有 CreditEventMapper；事件行锁、个人/管理端列表、来源摘要、
 * 个人概览聚合都集中在本 Mapper，便于保持既有座位预约代码不变。
 */
@Mapper
public interface CreditQueryMapper {

    @Select("SELECT * FROM credit_event WHERE id = #{id} FOR UPDATE")
    CreditEvent selectEventForUpdate(@Param("id") Long id);

    @Select("""
            <script>
            SELECT e.id, e.user_id, e.event_type, e.source_type, e.source_id, e.occur_time,
                   u.real_name AS student_name, u.user_no AS student_user_no
            FROM credit_event e
            INNER JOIN sys_user u ON u.id = e.user_id
            WHERE e.user_id = #{userId}
            <if test="eventType != null and eventType != ''">
              AND e.event_type = #{eventType}
            </if>
            ORDER BY e.occur_time DESC, e.id DESC
            </script>
            """)
    List<CreditEventVo> selectMyEvents(@Param("userId") Long userId,
                                       @Param("eventType") String eventType);

    @Select("""
            <script>
            SELECT e.id, e.user_id, e.event_type, e.source_type, e.source_id, e.occur_time,
                   u.real_name AS student_name, u.user_no AS student_user_no
            FROM credit_event e
            INNER JOIN sys_user u ON u.id = e.user_id
            WHERE 1 = 1
            <if test="keyword != null and keyword != ''">
              AND (u.real_name LIKE CONCAT('%', #{keyword}, '%')
                   OR u.user_no LIKE CONCAT('%', #{keyword}, '%'))
            </if>
            <if test="eventType != null and eventType != ''">
              AND e.event_type = #{eventType}
            </if>
            <if test='actionStatus != null and actionStatus == "NONE"'>
              AND NOT EXISTS (SELECT 1 FROM credit_action a WHERE a.event_id = e.id)
            </if>
            <if test='actionStatus != null and actionStatus == "VALID"'>
              AND EXISTS (SELECT 1 FROM credit_action a
                          WHERE a.event_id = e.id AND a.status = 'VALID')
            </if>
            <if test='actionStatus != null and actionStatus == "REVOKED"'>
              AND EXISTS (SELECT 1 FROM credit_action a
                          WHERE a.event_id = e.id AND a.status = 'REVOKED')
            </if>
            <if test='appealStatus != null and appealStatus == "NONE"'>
              AND NOT EXISTS (SELECT 1 FROM credit_appeal ap WHERE ap.event_id = e.id)
            </if>
            <if test='appealStatus != null and appealStatus != "" and appealStatus != "NONE"'>
              AND EXISTS (SELECT 1 FROM credit_appeal ap
                          WHERE ap.event_id = e.id AND ap.status = #{appealStatus})
            </if>
            <if test="startDate != null and startDate != ''">
              AND e.occur_time &gt;= CONCAT(#{startDate}, ' 00:00:00')
            </if>
            <if test="endDate != null and endDate != ''">
              AND e.occur_time &lt; DATE_ADD(CONCAT(#{endDate}, ' 00:00:00'), INTERVAL 1 DAY)
            </if>
            ORDER BY e.occur_time DESC, e.id DESC
            </script>
            """)
    List<CreditEventVo> selectEventsForAdmin(@Param("keyword") String keyword,
                                             @Param("eventType") String eventType,
                                             @Param("actionStatus") String actionStatus,
                                             @Param("appealStatus") String appealStatus,
                                             @Param("startDate") String startDate,
                                             @Param("endDate") String endDate);

    @Select("""
            SELECT e.id, e.user_id, e.event_type, e.source_type, e.source_id, e.occur_time,
                   u.real_name AS student_name, u.user_no AS student_user_no
            FROM credit_event e
            INNER JOIN sys_user u ON u.id = e.user_id
            WHERE e.id = #{id}
            """)
    CreditEventVo selectEventDetail(@Param("id") Long id);

    @Select("""
            SELECT a.*
            FROM credit_action a
            INNER JOIN credit_event e ON e.id = a.event_id
            WHERE e.user_id = #{userId} AND a.status = 'VALID'
            ORDER BY a.id DESC
            """)
    List<CreditAction> selectValidActionsByUser(@Param("userId") Long userId);

    @Select("""
            SELECT COUNT(*)
            FROM credit_appeal ap
            INNER JOIN credit_event e ON e.id = ap.event_id
            WHERE e.user_id = #{userId} AND ap.status = 'PENDING'
            """)
    long countPendingAppealsByUser(@Param("userId") Long userId);

    @Select("""
            <script>
            SELECT ap.id, ap.event_id, ap.student_id, ap.reason, ap.status,
                   ap.handler_id, ap.handle_time, ap.handle_remark, ap.created_at,
                   u.real_name AS student_name, u.user_no AS student_user_no,
                   e.event_type, e.occur_time,
                   a.status AS action_status, a.score_delta,
                   h.real_name AS handler_name
            FROM credit_appeal ap
            INNER JOIN credit_event e ON e.id = ap.event_id
            INNER JOIN sys_user u ON u.id = ap.student_id
            LEFT JOIN credit_action a ON a.event_id = ap.event_id
            LEFT JOIN sys_user h ON h.id = ap.handler_id
            WHERE 1 = 1
            <if test="status != null and status != ''">
              AND ap.status = #{status}
            </if>
            <if test="keyword != null and keyword != ''">
              AND (u.real_name LIKE CONCAT('%', #{keyword}, '%')
                   OR u.user_no LIKE CONCAT('%', #{keyword}, '%'))
            </if>
            ORDER BY ap.id DESC
            </script>
            """)
    List<CreditAppealVo> selectAppeals(@Param("status") String status,
                                       @Param("keyword") String keyword);

    @Select("""
            SELECT ap.id, ap.event_id, ap.student_id, ap.reason, ap.status,
                   ap.handler_id, ap.handle_time, ap.handle_remark, ap.created_at,
                   u.real_name AS student_name, u.user_no AS student_user_no,
                   e.event_type, e.occur_time,
                   a.status AS action_status, a.score_delta,
                   h.real_name AS handler_name
            FROM credit_appeal ap
            INNER JOIN credit_event e ON e.id = ap.event_id
            INNER JOIN sys_user u ON u.id = ap.student_id
            LEFT JOIN credit_action a ON a.event_id = ap.event_id
            LEFT JOIN sys_user h ON h.id = ap.handler_id
            WHERE ap.id = #{id}
            """)
    CreditAppealVo selectAppealById(@Param("id") Long id);

    @Select("""
            SELECT r.room_name, s.seat_label, sr.reserve_date, sr.start_time, sr.end_time
            FROM seat_reservation sr
            INNER JOIN seat s ON s.id = sr.seat_id
            INNER JOIN room r ON r.id = s.room_id
            WHERE sr.id = #{id}
            """)
    CreditSourceVo selectSeatSource(@Param("id") Long id);

    @Select("""
            SELECT e.name AS equipment_name, b.quantity, b.due_time
            FROM equipment_borrow b
            INNER JOIN equipment e ON e.id = b.equipment_id
            WHERE b.id = #{id}
            """)
    CreditSourceVo selectEquipmentSource(@Param("id") Long id);
}
