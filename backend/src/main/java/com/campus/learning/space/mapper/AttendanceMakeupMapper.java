package com.campus.learning.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.learning.space.entity.AttendanceMakeup;
import com.campus.learning.space.vo.StudentHomeVo;
import com.campus.learning.space.vo.TaskDetailVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 补签申请数据访问。
 */
@Mapper
public interface AttendanceMakeupMapper extends BaseMapper<AttendanceMakeup> {

    @Select("""
            SELECT m.id, m.task_id, m.student_id, u.user_no, u.real_name AS student_name,
                   m.reason, m.status, m.created_at, m.review_time, m.review_remark
            FROM attendance_makeup m
            INNER JOIN sys_user u ON u.id = m.student_id
            WHERE m.task_id = #{taskId}
            ORDER BY CASE WHEN m.status = 'PENDING' THEN 0 ELSE 1 END, m.id DESC
            """)
    List<TaskDetailVo.ApplicationRow> selectRowsByTask(@Param("taskId") Long taskId);

    @Select("""
            SELECT m.id, m.task_id, c.course_name, cs.session_date,
                   m.reason, m.status, m.created_at, m.review_remark
            FROM attendance_makeup m
            INNER JOIN attendance_task t ON t.id = m.task_id
            INNER JOIN course_session cs ON cs.id = t.course_session_id
            INNER JOIN course_class cc ON cc.id = cs.course_class_id
            INNER JOIN course c ON c.id = cc.course_id
            WHERE m.student_id = #{studentId}
            ORDER BY m.id DESC
            """)
    List<StudentHomeVo.ApplyRow> selectRowsByStudent(@Param("studentId") Long studentId);
}
