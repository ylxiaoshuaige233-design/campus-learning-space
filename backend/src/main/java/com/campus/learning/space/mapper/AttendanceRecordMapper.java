package com.campus.learning.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.learning.space.entity.AttendanceRecord;
import com.campus.learning.space.vo.StudentHomeVo;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 出勤结果数据访问。
 */
@Mapper
public interface AttendanceRecordMapper extends BaseMapper<AttendanceRecord> {

    /**
     * 为任务名单内尚无记录的学生批量生成 ABSENT。
     * NOT EXISTS 与 uk_task_student 共同保证重复执行不会产生重复记录。
     */
    @Insert("""
            INSERT INTO attendance_record (task_id, student_id, result_status)
            SELECT t.id, ccs.student_id, 'ABSENT'
            FROM attendance_task t
            INNER JOIN course_session cs ON cs.id = t.course_session_id
            INNER JOIN course_class_student ccs ON ccs.course_class_id = cs.course_class_id
            LEFT JOIN attendance_record r
                    ON r.task_id = t.id AND r.student_id = ccs.student_id
            WHERE t.id = #{taskId} AND r.id IS NULL
            """)
    int insertAbsentForTask(@Param("taskId") Long taskId);

    /**
     * 学生本人签到记录。
     */
    @Select("""
            SELECT r.task_id, c.course_name, cc.class_name,
                   cs.session_date, cs.start_time, cs.end_time,
                   t.status AS task_status, t.close_time,
                   r.result_status, r.sign_time
            FROM attendance_record r
            INNER JOIN attendance_task t ON t.id = r.task_id
            INNER JOIN course_session cs ON cs.id = t.course_session_id
            INNER JOIN course_class cc ON cc.id = cs.course_class_id
            INNER JOIN course c ON c.id = cc.course_id
            WHERE r.student_id = #{studentId}
            ORDER BY cs.session_date DESC, cs.start_time DESC, r.id DESC
            """)
    List<StudentHomeVo.RecordRow> selectMyRecords(@Param("studentId") Long studentId);
}
