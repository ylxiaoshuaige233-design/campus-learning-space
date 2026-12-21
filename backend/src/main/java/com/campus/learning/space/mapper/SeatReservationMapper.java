package com.campus.learning.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.learning.space.entity.SeatReservation;
import com.campus.learning.space.vo.SeatReservationVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

/**
 * 预约数据访问。列表与详情直接联表返回展示对象，
 * 条件中始终带 user_id，避免越权读取他人预约。
 */
@Mapper
public interface SeatReservationMapper extends BaseMapper<SeatReservation> {

    @Select("""
            <script>
            SELECT r.id, r.user_id, r.seat_id, r.reserve_date, r.start_time, r.end_time,
                   r.status, r.checkin_deadline, r.checkin_time, r.leave_start, r.leave_deadline,
                   r.actual_end_time,
                   r.release_reason, r.lock_version, r.created_at,
                   s.seat_label, s.row_no, s.col_no,
                   rm.id AS room_id, rm.room_name,
                   b.id AS building_id, b.name AS building_name
            FROM seat_reservation r
            INNER JOIN seat s ON s.id = r.seat_id
            INNER JOIN room rm ON rm.id = s.room_id
            INNER JOIN building b ON b.id = rm.building_id
            WHERE r.user_id = #{userId}
            <if test="date != null"> AND r.reserve_date = #{date} </if>
            <if test="status != null and status != ''"> AND r.status = #{status} </if>
            ORDER BY r.reserve_date DESC, r.start_time DESC, r.id DESC
            </script>
            """)
    List<SeatReservationVo> selectVoByUser(@Param("userId") Long userId,
                                           @Param("date") LocalDate date,
                                           @Param("status") String status);

    @Select("""
            SELECT r.id, r.user_id, r.seat_id, r.reserve_date, r.start_time, r.end_time,
                   r.status, r.checkin_deadline, r.checkin_time, r.leave_start, r.leave_deadline,
                   r.actual_end_time,
                   r.release_reason, r.lock_version, r.created_at,
                   s.seat_label, s.row_no, s.col_no,
                   rm.id AS room_id, rm.room_name,
                   b.id AS building_id, b.name AS building_name
            FROM seat_reservation r
            INNER JOIN seat s ON s.id = r.seat_id
            INNER JOIN room rm ON rm.id = s.room_id
            INNER JOIN building b ON b.id = rm.building_id
            WHERE r.id = #{id} AND r.user_id = #{userId}
            """)
    SeatReservationVo selectVoByIdAndUser(@Param("id") Long id, @Param("userId") Long userId);
}
