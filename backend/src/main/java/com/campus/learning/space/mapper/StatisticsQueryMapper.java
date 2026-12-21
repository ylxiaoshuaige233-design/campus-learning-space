package com.campus.learning.space.mapper;

import com.campus.learning.space.vo.StatisticsCountVo;
import com.campus.learning.space.vo.StatisticsDailyCountVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 统计只读查询。全部来自真实业务表聚合，不写任何数据。
 */
@Mapper
public interface StatisticsQueryMapper {

    @Select("""
            SELECT r.role_code AS item_key, COUNT(*) AS total
            FROM sys_user u
            INNER JOIN sys_role r ON r.id = u.role_id
            GROUP BY r.role_code
            """)
    List<StatisticsCountVo> countUsersByRole();

    @Select("SELECT status AS item_key, COUNT(*) AS total FROM sys_user GROUP BY status")
    List<StatisticsCountVo> countUsersByStatus();

    @Select("""
            SELECT status AS item_key, COUNT(*) AS total
            FROM seat_reservation
            WHERE reserve_date BETWEEN #{startDate} AND #{endDate}
            GROUP BY status
            """)
    List<StatisticsCountVo> countSeatStatus(@Param("startDate") String startDate,
                                            @Param("endDate") String endDate);

    @Select("""
            SELECT
              COALESCE(SUM(checkin_time IS NOT NULL), 0) AS checkedIn,
              COALESCE(SUM(release_reason = 'NO_SHOW'), 0) AS noShow,
              COALESCE(SUM(release_reason = 'LEAVE_TIMEOUT'), 0) AS leaveTimeout
            FROM seat_reservation
            WHERE reserve_date BETWEEN #{startDate} AND #{endDate}
            """)
    Map<String, Object> sumSeatFacts(@Param("startDate") String startDate,
                                     @Param("endDate") String endDate);

    @Select("""
            SELECT rec.result_status AS item_key, COUNT(*) AS total
            FROM attendance_record rec
            INNER JOIN attendance_task t ON t.id = rec.task_id
            INNER JOIN course_session cs ON cs.id = t.course_session_id
            WHERE cs.session_date BETWEEN #{startDate} AND #{endDate}
            GROUP BY rec.result_status
            """)
    List<StatisticsCountVo> countAttendanceResults(@Param("startDate") String startDate,
                                                   @Param("endDate") String endDate);

    @Select("""
            SELECT COUNT(DISTINCT t.id)
            FROM attendance_task t
            INNER JOIN course_session cs ON cs.id = t.course_session_id
            WHERE cs.session_date BETWEEN #{startDate} AND #{endDate}
            """)
    Long countAttendanceTasks(@Param("startDate") String startDate,
                              @Param("endDate") String endDate);

    @Select("""
            SELECT status AS item_key, COUNT(*) AS total
            FROM room_reservation
            WHERE reserve_date BETWEEN #{startDate} AND #{endDate}
            GROUP BY status
            """)
    List<StatisticsCountVo> countRoomStatus(@Param("startDate") String startDate,
                                            @Param("endDate") String endDate);

    @Select("""
            SELECT status AS item_key, COUNT(*) AS total
            FROM activity
            WHERE DATE(start_time) BETWEEN #{startDate} AND #{endDate}
            GROUP BY status
            """)
    List<StatisticsCountVo> countActivityStatus(@Param("startDate") String startDate,
                                                @Param("endDate") String endDate);

    @Select("""
            SELECT COUNT(*)
            FROM activity_enrollment e
            INNER JOIN activity a ON a.id = e.activity_id
            WHERE e.status = 'APPROVED'
              AND DATE(a.start_time) BETWEEN #{startDate} AND #{endDate}
            """)
    Long countApprovedEnrollments(@Param("startDate") String startDate,
                                  @Param("endDate") String endDate);

    @Select("""
            SELECT COUNT(*)
            FROM activity_sign_record sr
            INNER JOIN activity_enrollment e ON e.id = sr.enrollment_id
            INNER JOIN activity a ON a.id = e.activity_id
            WHERE DATE(a.start_time) BETWEEN #{startDate} AND #{endDate}
            """)
    Long countActivitySigns(@Param("startDate") String startDate,
                            @Param("endDate") String endDate);

    @Select("""
            SELECT COUNT(*)
            FROM activity_feedback f
            INNER JOIN activity a ON a.id = f.activity_id
            WHERE DATE(a.start_time) BETWEEN #{startDate} AND #{endDate}
            """)
    Long countActivityFeedback(@Param("startDate") String startDate,
                               @Param("endDate") String endDate);

    @Select("SELECT status AS item_key, COUNT(*) AS total FROM equipment_borrow GROUP BY status")
    List<StatisticsCountVo> countEquipmentStatus();

    @Select("""
            SELECT
              COALESCE(SUM(total_qty), 0) AS totalQty,
              COALESCE(SUM(available_qty), 0) AS availableQty,
              COALESCE(SUM(locked_qty), 0) AS lockedQty,
              COALESCE(SUM(borrowed_qty), 0) AS borrowedQty,
              COALESCE(SUM(repairing_qty), 0) AS repairingQty
            FROM equipment
            """)
    Map<String, Object> sumEquipmentStock();

    @Select("SELECT COALESCE(SUM(quantity), 0) FROM equipment_borrow WHERE status = 'BORROWED'")
    Long sumBorrowedQuantity();

    @Select("SELECT COUNT(*) FROM equipment_borrow WHERE overdue_flag = 1")
    Long countOverdueBorrows();

    @Select("""
            SELECT
              COALESCE(SUM(DATE(review_time) BETWEEN #{startDate} AND #{endDate}), 0) AS reviewed,
              COALESCE(SUM(DATE(pickup_time) BETWEEN #{startDate} AND #{endDate}), 0) AS pickedUp,
              COALESCE(SUM(DATE(return_time) BETWEEN #{startDate} AND #{endDate}), 0) AS returned
            FROM equipment_borrow
            """)
    Map<String, Object> sumEquipmentRange(@Param("startDate") String startDate,
                                          @Param("endDate") String endDate);

    @Select("""
            SELECT event_type AS item_key, COUNT(*) AS total
            FROM credit_event
            WHERE occur_time >= #{startTime} AND occur_time < #{endTime}
            GROUP BY event_type
            """)
    List<StatisticsCountVo> countCreditEvents(@Param("startTime") LocalDateTime startTime,
                                              @Param("endTime") LocalDateTime endTime);

    @Select("""
            SELECT ca.status AS item_key, COUNT(*) AS total
            FROM credit_action ca
            INNER JOIN credit_event ce ON ce.id = ca.event_id
            WHERE ce.occur_time >= #{startTime} AND ce.occur_time < #{endTime}
            GROUP BY ca.status
            """)
    List<StatisticsCountVo> countCreditActions(@Param("startTime") LocalDateTime startTime,
                                               @Param("endTime") LocalDateTime endTime);

    @Select("""
            SELECT status AS item_key, COUNT(*) AS total
            FROM credit_appeal
            WHERE created_at >= #{startTime} AND created_at < #{endTime}
            GROUP BY status
            """)
    List<StatisticsCountVo> countCreditAppeals(@Param("startTime") LocalDateTime startTime,
                                               @Param("endTime") LocalDateTime endTime);

    @Select("""
            SELECT status AS item_key, COUNT(*) AS total
            FROM repair_ticket
            WHERE created_at >= #{startTime} AND created_at < #{endTime}
            GROUP BY status
            """)
    List<StatisticsCountVo> countRepairStatus(@Param("startTime") LocalDateTime startTime,
                                              @Param("endTime") LocalDateTime endTime);

    @Select("""
            SELECT target_type AS item_key, COUNT(*) AS total
            FROM repair_ticket
            WHERE created_at >= #{startTime} AND created_at < #{endTime}
            GROUP BY target_type
            """)
    List<StatisticsCountVo> countRepairTarget(@Param("startTime") LocalDateTime startTime,
                                              @Param("endTime") LocalDateTime endTime);

    @Select("""
            SELECT DATE_FORMAT(reserve_date, '%Y-%m-%d') AS stat_date, COUNT(*) AS total
            FROM seat_reservation
            WHERE reserve_date >= #{startDate}
            GROUP BY reserve_date
            """)
    List<StatisticsDailyCountVo> seatTrend(@Param("startDate") String startDate);

    @Select("""
            SELECT DATE_FORMAT(reserve_date, '%Y-%m-%d') AS stat_date, COUNT(*) AS total
            FROM room_reservation
            WHERE reserve_date >= #{startDate}
            GROUP BY reserve_date
            """)
    List<StatisticsDailyCountVo> roomTrend(@Param("startDate") String startDate);

    @Select("""
            SELECT DATE_FORMAT(pickup_time, '%Y-%m-%d') AS stat_date, COUNT(*) AS total
            FROM equipment_borrow
            WHERE pickup_time >= #{startTime}
            GROUP BY DATE(pickup_time)
            """)
    List<StatisticsDailyCountVo> equipmentPickupTrend(@Param("startTime") LocalDateTime startTime);

    @Select("""
            SELECT DATE_FORMAT(created_at, '%Y-%m-%d') AS stat_date, COUNT(*) AS total
            FROM repair_ticket
            WHERE created_at >= #{startTime}
            GROUP BY DATE(created_at)
            """)
    List<StatisticsDailyCountVo> repairTrend(@Param("startTime") LocalDateTime startTime);
}
