package com.campus.learning.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.learning.space.entity.AttendanceLeave;
import com.campus.learning.space.vo.StudentHomeVo;
import com.campus.learning.space.vo.TaskDetailVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 请假申请数据访问。
 */
@Mapper
public interface AttendanceLeaveMapper extends BaseMapper<AttendanceLeave> {

    @Select("""
            SELECT l.id, l.task_id, l.student_id, u.user_no, u.real_name AS student_name,
                   l.reason, l.status, l.created_at, l.review_time, l.review_remark
            FROM attendance_leave l
            INNER JOIN sys_user u ON u.id = l.student_id
            WHERE l.task_id = #{taskId}
            ORDER BY CASE WHEN l.status = 'PENDING' THEN 0 ELSE 1 END, l.id DESC
            """)
    List<TaskDetailVo.ApplicationRow> selectRowsByTask(@Param("taskId") Long taskId);

    @Select("""
            SELECT l.id, l.task_id, c.course_name, cs.session_date,
                   l.reason, l.status, l.created_at, l.review_remark
            FROM attendance_leave l
            INNER JOIN attendance_task t ON t.id = l.task_id
            INNER JOIN course_session cs ON cs.id = t.course_session_id
            INNER JOIN course_class cc ON cc.id = cs.course_class_id
            INNER JOIN course c ON c.id = cc.course_id
            WHERE l.student_id = #{studentId}
            ORDER BY l.id DESC
            """)
    List<StudentHomeVo.ApplyRow> selectRowsByStudent(@Param("studentId") Long studentId);
}
