package com.campus.learning.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.learning.space.entity.RoomReservation;
import com.campus.learning.space.vo.RoomOccupancyVo;
import com.campus.learning.space.vo.RoomReservationVo;
import com.campus.learning.space.vo.RoomVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 教室预约数据访问。
 *
 * 列表与详情直接联表返回展示对象；教师查询条件始终带 applicant_id，
 * 避免通过参数读取他人预约。审核、取消、自动结束使用 FOR UPDATE 锁定预约行。
 */
@Mapper
public interface RoomReservationMapper extends BaseMapper<RoomReservation> {

    /** 审核、取消、自动结束时锁定预约行 */
    @Select("SELECT * FROM room_reservation WHERE id = #{id} FOR UPDATE")
    RoomReservation selectByIdForUpdate(@Param("id") Long id);

    @Select("""
            <script>
            SELECT rr.id, rr.applicant_id, rr.room_id, rr.reserve_date, rr.start_time, rr.end_time,
                   rr.people_count, rr.purpose, rr.status, rr.reviewer_id, rr.review_time,
                   rr.reject_reason, rr.actual_end_time, rr.release_reason, rr.created_at,
                   r.room_name, r.room_type, r.capacity,
                   b.name AS building_name,
                   u.real_name AS applicant_name, u.user_no AS applicant_user_no,
                   ru.real_name AS reviewer_name
            FROM room_reservation rr
            INNER JOIN room r ON r.id = rr.room_id
            INNER JOIN building b ON b.id = r.building_id
            INNER JOIN sys_user u ON u.id = rr.applicant_id
            LEFT JOIN sys_user ru ON ru.id = rr.reviewer_id
            WHERE rr.applicant_id = #{applicantId}
            <if test="status != null and status != ''"> AND rr.status = #{status} </if>
            <if test="date != null"> AND rr.reserve_date = #{date} </if>
            ORDER BY rr.reserve_date DESC, rr.start_time DESC, rr.id DESC
            </script>
            """)
    List<RoomReservationVo> selectMyReservations(@Param("applicantId") Long applicantId,
                                                 @Param("status") String status,
                                                 @Param("date") LocalDate date);

    @Select("""
            SELECT rr.id, rr.applicant_id, rr.room_id, rr.reserve_date, rr.start_time, rr.end_time,
                   rr.people_count, rr.purpose, rr.status, rr.reviewer_id, rr.review_time,
                   rr.reject_reason, rr.actual_end_time, rr.release_reason, rr.created_at,
                   r.room_name, r.room_type, r.capacity,
                   b.name AS building_name,
                   u.real_name AS applicant_name, u.user_no AS applicant_user_no,
                   ru.real_name AS reviewer_name
            FROM room_reservation rr
            INNER JOIN room r ON r.id = rr.room_id
            INNER JOIN building b ON b.id = r.building_id
            INNER JOIN sys_user u ON u.id = rr.applicant_id
            LEFT JOIN sys_user ru ON ru.id = rr.reviewer_id
            WHERE rr.id = #{id} AND rr.applicant_id = #{applicantId}
            """)
    RoomReservationVo selectVoByIdAndUser(@Param("id") Long id,
                                          @Param("applicantId") Long applicantId);

    @Select("""
            <script>
            SELECT rr.id, rr.applicant_id, rr.room_id, rr.reserve_date, rr.start_time, rr.end_time,
                   rr.people_count, rr.purpose, rr.status, rr.reviewer_id, rr.review_time,
                   rr.reject_reason, rr.actual_end_time, rr.release_reason, rr.created_at,
                   r.room_name, r.room_type, r.capacity,
                   b.name AS building_name,
                   u.real_name AS applicant_name, u.user_no AS applicant_user_no,
                   ru.real_name AS reviewer_name
            FROM room_reservation rr
            INNER JOIN room r ON r.id = rr.room_id
            INNER JOIN building b ON b.id = r.building_id
            INNER JOIN sys_user u ON u.id = rr.applicant_id
            LEFT JOIN sys_user ru ON ru.id = rr.reviewer_id
            WHERE 1 = 1
            <if test="status != null and status != ''"> AND rr.status = #{status} </if>
            <if test="date != null"> AND rr.reserve_date = #{date} </if>
            <if test="roomId != null"> AND rr.room_id = #{roomId} </if>
            ORDER BY CASE WHEN rr.status = 'PENDING' THEN 0 ELSE 1 END,
                     rr.reserve_date DESC, rr.start_time DESC, rr.id DESC
            </script>
            """)
    List<RoomReservationVo> selectAdminReservations(@Param("status") String status,
                                                    @Param("date") LocalDate date,
                                                    @Param("roomId") Long roomId);

    @Select("""
            SELECT rr.id, rr.applicant_id, rr.room_id, rr.reserve_date, rr.start_time, rr.end_time,
                   rr.people_count, rr.purpose, rr.status, rr.reviewer_id, rr.review_time,
                   rr.reject_reason, rr.actual_end_time, rr.release_reason, rr.created_at,
                   r.room_name, r.room_type, r.capacity,
                   b.name AS building_name,
                   u.real_name AS applicant_name, u.user_no AS applicant_user_no,
                   ru.real_name AS reviewer_name
            FROM room_reservation rr
            INNER JOIN room r ON r.id = rr.room_id
            INNER JOIN building b ON b.id = r.building_id
            INNER JOIN sys_user u ON u.id = rr.applicant_id
            LEFT JOIN sys_user ru ON ru.id = rr.reviewer_id
            WHERE rr.id = #{id}
            """)
    RoomReservationVo selectReservationDetail(@Param("id") Long id);

    /**
     * 可预约房间：开放楼栋 + 开放房间 + SEMINAR/CLASSROOM；
     * 指定日期与时间段时排除该时段已有 room_occupation 的房间。
     */
    @Select("""
            <script>
            SELECT r.id, r.building_id, b.name AS building_name, r.room_name, r.floor_no,
                   r.room_type, r.capacity, r.equipment_desc, r.status
            FROM room r
            INNER JOIN building b ON b.id = r.building_id
            WHERE b.status = 'ENABLED'
              AND r.status = 'OPEN'
              AND r.room_type IN ('SEMINAR', 'CLASSROOM')
            <if test="roomType != null and roomType != ''"> AND r.room_type = #{roomType} </if>
            <if test="buildingId != null"> AND r.building_id = #{buildingId} </if>
            <if test="peopleCount != null"> AND r.capacity &gt;= #{peopleCount} </if>
            <if test="keyword != null and keyword != ''">
              AND (r.room_name LIKE CONCAT('%', #{keyword}, '%')
                   OR r.equipment_desc LIKE CONCAT('%', #{keyword}, '%'))
            </if>
            <if test="date != null">
              AND NOT EXISTS (
                  SELECT 1 FROM room_occupation o
                  WHERE o.room_id = r.id
                    AND o.occupy_date = #{date}
                    AND o.slot_index &gt;= #{startSlot}
                    AND o.slot_index &lt; #{endSlot}
              )
            </if>
            ORDER BY r.building_id, r.floor_no, r.id
            </script>
            """)
    List<RoomVo> selectAvailableRooms(@Param("date") LocalDate date,
                                      @Param("startSlot") Integer startSlot,
                                      @Param("endSlot") Integer endSlot,
                                      @Param("peopleCount") Integer peopleCount,
                                      @Param("buildingId") Long buildingId,
                                      @Param("roomType") String roomType,
                                      @Param("keyword") String keyword);

    @Select("""
            SELECT COUNT(*) FROM room_occupation
            WHERE room_id = #{roomId}
              AND occupy_date = #{date}
              AND slot_index >= #{startSlot}
              AND slot_index < #{endSlot}
            """)
    int countOccupationConflicts(@Param("roomId") Long roomId,
                                 @Param("date") LocalDate date,
                                 @Param("startSlot") int startSlot,
                                 @Param("endSlot") int endSlot);

    /** 指定日期的有效占用槽，带来源标签 */
    @Select("""
            <script>
            SELECT o.room_id, o.slot_index, o.source_type,
                   CASE o.source_type
                     WHEN 'COURSE_SESSION' THEN CONCAT(COALESCE(c.course_name, '课程'), ' · ', COALESCE(cc.class_name, ''))
                     WHEN 'ROOM_RESERVATION' THEN CONCAT('教室预约 · ', COALESCE(u.real_name, '教师'))
                     WHEN 'ACTIVITY' THEN CONCAT('活动 · ', COALESCE(a.title, '活动占用'))
                     ELSE o.source_type
                   END AS source_label
            FROM room_occupation o
            LEFT JOIN course_session cs ON o.source_type = 'COURSE_SESSION' AND cs.id = o.source_id
            LEFT JOIN course_class cc ON cc.id = cs.course_class_id
            LEFT JOIN course c ON c.id = cc.course_id
            LEFT JOIN room_reservation rr ON o.source_type = 'ROOM_RESERVATION' AND rr.id = o.source_id
            LEFT JOIN sys_user u ON u.id = rr.applicant_id
            LEFT JOIN activity a ON o.source_type = 'ACTIVITY' AND a.id = o.source_id
            WHERE o.occupy_date = #{date}
              AND o.slot_index &gt;= #{openSlot}
              AND o.slot_index &lt; #{closeSlot}
            <if test="buildingId != null">
              AND o.room_id IN (SELECT id FROM room WHERE building_id = #{buildingId})
            </if>
            <if test="roomId != null"> AND o.room_id = #{roomId} </if>
            ORDER BY o.room_id, o.slot_index
            </script>
            """)
    List<RoomOccupancyVo.OccupiedSlotRow> selectOccupiedSlots(@Param("date") LocalDate date,
                                                              @Param("openSlot") int openSlot,
                                                              @Param("closeSlot") int closeSlot,
                                                              @Param("buildingId") Long buildingId,
                                                              @Param("roomId") Long roomId);

    /** 占用视图中的房间：只取 SEMINAR / CLASSROOM */
    @Select("""
            <script>
            SELECT r.id, r.building_id, b.name AS building_name, r.room_name, r.floor_no,
                   r.room_type, r.capacity, r.equipment_desc, r.status
            FROM room r
            INNER JOIN building b ON b.id = r.building_id
            WHERE r.room_type IN ('SEMINAR', 'CLASSROOM')
            <if test="buildingId != null"> AND r.building_id = #{buildingId} </if>
            <if test="roomId != null"> AND r.id = #{roomId} </if>
            ORDER BY r.building_id, r.floor_no, r.id
            </script>
            """)
    List<RoomVo> selectOccupancyRooms(@Param("buildingId") Long buildingId,
                                      @Param("roomId") Long roomId);

    /** 已到结束时间且仍为 APPROVED 的预约主键，供自动结束任务逐条处理 */
    @Select("""
            SELECT id FROM room_reservation
            WHERE status = 'APPROVED'
              AND TIMESTAMP(reserve_date, end_time) <= #{now}
            ORDER BY id
            LIMIT #{limit}
            """)
    List<Long> selectReleaseCandidateIds(@Param("now") LocalDateTime now,
                                         @Param("limit") int limit);
}
