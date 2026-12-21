package com.campus.learning.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.learning.space.entity.AttendanceTask;
import com.campus.learning.space.vo.StudentHomeVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 签到任务数据访问。
 */
@Mapper
public interface AttendanceTaskMapper extends BaseMapper<AttendanceTask> {

    /**
     * 锁定任务行，用于签到与审核串行化，防止并发重复写入。
     */
    @Select("""
            SELECT id, course_session_id, teacher_id, late_after_minutes, open_time, close_time,
                   token_value, token_expire_at, refresh_seconds, status
            FROM attendance_task
            WHERE id = #{id}
            FOR UPDATE
            """)
    AttendanceTask selectTaskForUpdate(@Param("id") Long id);

    /**
     * 学生当前可签到的任务（任务开放且未到结束时间）。
     */
    @Select("""
            SELECT t.id AS task_id, c.course_name, cc.class_name, r.room_name,
                   cs.session_date, cs.start_time, cs.end_time,
                   t.open_time, t.close_time, t.status,
                   rec.result_status, rec.sign_time
            FROM attendance_task t
            INNER JOIN course_session cs ON cs.id = t.course_session_id
            INNER JOIN course_class cc ON cc.id = cs.course_class_id
            INNER JOIN course c ON c.id = cc.course_id
            INNER JOIN room r ON r.id = cs.room_id
            INNER JOIN course_class_student ccs
                    ON ccs.course_class_id = cc.id AND ccs.student_id = #{studentId}
            LEFT JOIN attendance_record rec
                    ON rec.task_id = t.id AND rec.student_id = #{studentId}
            WHERE t.status = 'OPEN' AND t.close_time >= #{now}
              AND (rec.result_status IS NULL OR rec.result_status = 'LEAVE')
            ORDER BY t.open_time, t.id
            """)
    List<StudentHomeVo.TaskCard> selectStudentOpenTasks(@Param("studentId") Long studentId,
                                                        @Param("now") LocalDateTime now);
}
