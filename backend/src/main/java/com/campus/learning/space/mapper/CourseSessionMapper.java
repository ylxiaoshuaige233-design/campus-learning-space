package com.campus.learning.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.learning.space.entity.CourseSession;
import com.campus.learning.space.vo.SessionVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 课次数据访问。
 */
@Mapper
public interface CourseSessionMapper extends BaseMapper<CourseSession> {

    @Select("""
            SELECT cs.id, cs.session_date, cs.start_time, cs.end_time, cs.status,
                   r.id AS room_id, r.room_name, b.name AS building_name,
                   t.id AS task_id, t.status AS task_status, t.open_time, t.close_time
            FROM course_session cs
            INNER JOIN room r ON r.id = cs.room_id
            INNER JOIN building b ON b.id = r.building_id
            LEFT JOIN attendance_task t ON t.course_session_id = cs.id
            WHERE cs.course_class_id = #{classId}
            ORDER BY cs.session_date DESC, cs.start_time DESC, cs.id DESC
            """)
    List<SessionVo> selectSessionsByClass(@Param("classId") Long classId);
}
