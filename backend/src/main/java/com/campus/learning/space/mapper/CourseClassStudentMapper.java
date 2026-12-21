package com.campus.learning.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.learning.space.entity.CourseClassStudent;
import com.campus.learning.space.vo.ClassStudentVo;
import com.campus.learning.space.vo.StudentHomeVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 教学班名单数据访问。
 */
@Mapper
public interface CourseClassStudentMapper extends BaseMapper<CourseClassStudent> {

    @Select("""
            SELECT u.id AS student_id, u.user_no, u.real_name
            FROM course_class_student ccs
            INNER JOIN sys_user u ON u.id = ccs.student_id
            WHERE ccs.course_class_id = #{classId}
            ORDER BY u.user_no
            """)
    List<ClassStudentVo> selectStudents(@Param("classId") Long classId);

    /**
     * 校验学生是否属于该签到任务对应课次的教学班名单。
     */
    @Select("""
            SELECT COUNT(*)
            FROM attendance_task t
            INNER JOIN course_session cs ON cs.id = t.course_session_id
            INNER JOIN course_class_student ccs ON ccs.course_class_id = cs.course_class_id
            WHERE t.id = #{taskId} AND ccs.student_id = #{studentId}
            """)
    int countByTaskAndStudent(@Param("taskId") Long taskId, @Param("studentId") Long studentId);

    /**
     * 学生本人所属课程与教学班。
     */
    @Select("""
            SELECT c.id AS course_id, c.course_name, c.semester,
                   cc.id AS class_id, cc.class_name,
                   (SELECT COUNT(*) FROM course_class_student x WHERE x.course_class_id = cc.id) AS student_count
            FROM course_class_student ccs
            INNER JOIN course_class cc ON cc.id = ccs.course_class_id
            INNER JOIN course c ON c.id = cc.course_id
            WHERE ccs.student_id = #{studentId}
            ORDER BY c.id
            """)
    List<StudentHomeVo.CourseCard> selectStudentCourses(@Param("studentId") Long studentId);
}
