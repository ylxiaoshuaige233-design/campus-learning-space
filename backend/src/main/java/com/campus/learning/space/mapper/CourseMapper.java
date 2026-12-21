package com.campus.learning.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.learning.space.entity.Course;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 课程数据访问。教师相关查询始终带 teacher_id 条件。
 */
@Mapper
public interface CourseMapper extends BaseMapper<Course> {

    @Select("""
            SELECT id, course_name, teacher_id, semester, status
            FROM course
            WHERE teacher_id = #{teacherId}
            ORDER BY id
            """)
    List<Course> selectByTeacher(@Param("teacherId") Long teacherId);
}
