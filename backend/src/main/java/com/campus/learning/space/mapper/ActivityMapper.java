package com.campus.learning.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.learning.space.entity.Activity;
import com.campus.learning.space.vo.ActivityVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 学习活动数据访问。
 *
 * 列表查询直接联表返回展示对象；发布、取消、审核报名时使用 FOR UPDATE
 * 锁定活动行，串行化容量判断。学生查询始终带 student_id，只返回本人的报名状态。
 */
@Mapper
public interface ActivityMapper extends BaseMapper<Activity> {

    @Select("SELECT * FROM activity WHERE id = #{id} FOR UPDATE")
    Activity selectByIdForUpdate(@Param("id") Long id);

    @Select("""
            <script>
            SELECT a.id, a.title, a.activity_type, a.organizer_id, a.room_id, a.start_time, a.end_time,
                   a.capacity, a.enroll_deadline, a.join_condition, a.status, a.description, a.created_at,
                   r.room_name, r.room_type, b.name AS building_name, u.real_name AS organizer_name,
                   (SELECT COUNT(*) FROM activity_enrollment e WHERE e.activity_id = a.id AND e.status = 'APPROVED') AS approved_count,
                   (SELECT COUNT(*) FROM activity_enrollment e WHERE e.activity_id = a.id AND e.status = 'PENDING') AS pending_count,
                   (SELECT COUNT(*) FROM activity_sign_record sr
                      INNER JOIN activity_sign_task st ON st.id = sr.sign_task_id
                      WHERE st.activity_id = a.id) AS signed_count,
                   (SELECT COUNT(*) FROM activity_feedback f WHERE f.activity_id = a.id) AS feedback_count
            FROM activity a
            INNER JOIN room r ON r.id = a.room_id
            INNER JOIN building b ON b.id = r.building_id
            INNER JOIN sys_user u ON u.id = a.organizer_id
            WHERE a.organizer_id = #{organizerId}
            <if test="status != null and status != ''"> AND a.status = #{status} </if>
            ORDER BY a.start_time DESC, a.id DESC
            </script>
            """)
    List<ActivityVo> selectMine(@Param("organizerId") Long organizerId,
                                @Param("status") String status);

    @Select("""
            <script>
            SELECT a.id, a.title, a.activity_type, a.organizer_id, a.room_id, a.start_time, a.end_time,
                   a.capacity, a.enroll_deadline, a.join_condition, a.status, a.description, a.created_at,
                   r.room_name, r.room_type, b.name AS building_name, u.real_name AS organizer_name,
                   (SELECT COUNT(*) FROM activity_enrollment e WHERE e.activity_id = a.id AND e.status = 'APPROVED') AS approved_count,
                   (SELECT COUNT(*) FROM activity_enrollment e WHERE e.activity_id = a.id AND e.status = 'PENDING') AS pending_count,
                   (SELECT COUNT(*) FROM activity_sign_record sr
                      INNER JOIN activity_sign_task st ON st.id = sr.sign_task_id
                      WHERE st.activity_id = a.id) AS signed_count,
                   (SELECT COUNT(*) FROM activity_feedback f WHERE f.activity_id = a.id) AS feedback_count
                   <if test="studentId != null">
                   , (SELECT e.id FROM activity_enrollment e
                        WHERE e.activity_id = a.id AND e.student_id = #{studentId} LIMIT 1) AS my_enrollment_id
                   , (SELECT e.status FROM activity_enrollment e
                        WHERE e.activity_id = a.id AND e.student_id = #{studentId} LIMIT 1) AS my_enrollment_status
                   , (SELECT e.review_remark FROM activity_enrollment e
                        WHERE e.activity_id = a.id AND e.student_id = #{studentId} LIMIT 1) AS my_enrollment_remark
                   </if>
            FROM activity a
            INNER JOIN room r ON r.id = a.room_id
            INNER JOIN building b ON b.id = r.building_id
            INNER JOIN sys_user u ON u.id = a.organizer_id
            WHERE a.id = #{id}
            </script>
            """)
    ActivityVo selectActivityDetail(@Param("id") Long id,
                                    @Param("studentId") Long studentId);

    /** 学生可报名列表：已发布且未结束 */
    @Select("""
            <script>
            SELECT a.id, a.title, a.activity_type, a.organizer_id, a.room_id, a.start_time, a.end_time,
                   a.capacity, a.enroll_deadline, a.join_condition, a.status, a.description, a.created_at,
                   r.room_name, r.room_type, b.name AS building_name, u.real_name AS organizer_name,
                   (SELECT COUNT(*) FROM activity_enrollment e WHERE e.activity_id = a.id AND e.status = 'APPROVED') AS approved_count,
                   (SELECT COUNT(*) FROM activity_enrollment e WHERE e.activity_id = a.id AND e.status = 'PENDING') AS pending_count,
                   (SELECT COUNT(*) FROM activity_sign_record sr
                      INNER JOIN activity_sign_task st ON st.id = sr.sign_task_id
                      WHERE st.activity_id = a.id) AS signed_count,
                   (SELECT COUNT(*) FROM activity_feedback f WHERE f.activity_id = a.id) AS feedback_count,
                   (SELECT e.id FROM activity_enrollment e
                      WHERE e.activity_id = a.id AND e.student_id = #{studentId} LIMIT 1) AS my_enrollment_id,
                   (SELECT e.status FROM activity_enrollment e
                      WHERE e.activity_id = a.id AND e.student_id = #{studentId} LIMIT 1) AS my_enrollment_status,
                   (SELECT e.review_remark FROM activity_enrollment e
                      WHERE e.activity_id = a.id AND e.student_id = #{studentId} LIMIT 1) AS my_enrollment_remark
            FROM activity a
            INNER JOIN room r ON r.id = a.room_id
            INNER JOIN building b ON b.id = r.building_id
            INNER JOIN sys_user u ON u.id = a.organizer_id
            WHERE a.status = 'PUBLISHED' AND a.end_time >= #{now}
            <if test="activityType != null and activityType != ''"> AND a.activity_type = #{activityType} </if>
            <if test="keyword != null and keyword != ''">
              AND (a.title LIKE CONCAT('%', #{keyword}, '%')
                   OR a.description LIKE CONCAT('%', #{keyword}, '%')
                   OR a.join_condition LIKE CONCAT('%', #{keyword}, '%'))
            </if>
            ORDER BY a.start_time ASC, a.id ASC
            </script>
            """)
    List<ActivityVo> selectStudentActivities(@Param("studentId") Long studentId,
                                             @Param("activityType") String activityType,
                                             @Param("keyword") String keyword,
                                             @Param("now") LocalDateTime now);

    /** 学生我的报名：按报名记录联表活动 */
    @Select("""
            SELECT a.id, a.title, a.activity_type, a.organizer_id, a.room_id, a.start_time, a.end_time,
                   a.capacity, a.enroll_deadline, a.join_condition, a.status, a.description, a.created_at,
                   r.room_name, r.room_type, b.name AS building_name, u.real_name AS organizer_name,
                   e.id AS my_enrollment_id, e.status AS my_enrollment_status,
                   e.review_remark AS my_enrollment_remark,
                   (SELECT COUNT(*) FROM activity_enrollment x WHERE x.activity_id = a.id AND x.status = 'APPROVED') AS approved_count,
                   (SELECT COUNT(*) FROM activity_enrollment x WHERE x.activity_id = a.id AND x.status = 'PENDING') AS pending_count,
                   (SELECT COUNT(*) FROM activity_sign_record sr
                      INNER JOIN activity_sign_task st ON st.id = sr.sign_task_id
                      WHERE st.activity_id = a.id) AS signed_count,
                   (SELECT COUNT(*) FROM activity_feedback f WHERE f.activity_id = a.id) AS feedback_count
            FROM activity_enrollment e
            INNER JOIN activity a ON a.id = e.activity_id
            INNER JOIN room r ON r.id = a.room_id
            INNER JOIN building b ON b.id = r.building_id
            INNER JOIN sys_user u ON u.id = a.organizer_id
            WHERE e.student_id = #{studentId}
            ORDER BY a.start_time DESC, a.id DESC
            """)
    List<ActivityVo> selectMyEnrolledActivities(@Param("studentId") Long studentId);

    @Select("""
            SELECT id FROM activity
            WHERE status = 'PUBLISHED' AND end_time <= #{now}
            ORDER BY id
            LIMIT #{limit}
            """)
    List<Long> selectReleaseCandidateIds(@Param("now") LocalDateTime now,
                                         @Param("limit") int limit);
}
