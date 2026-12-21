package com.campus.learning.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.learning.space.entity.ActivityEnrollment;
import com.campus.learning.space.vo.ActivityEnrollmentVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 活动报名数据访问。
 */
@Mapper
public interface ActivityEnrollmentMapper extends BaseMapper<ActivityEnrollment> {

    /** 活动报名名单，待审核优先 */
    @Select("""
            SELECT e.id, e.activity_id, e.student_id, e.status, e.apply_time, e.review_time, e.review_remark,
                   u.real_name AS student_name, u.user_no AS student_no
            FROM activity_enrollment e
            INNER JOIN sys_user u ON u.id = e.student_id
            WHERE e.activity_id = #{activityId}
            ORDER BY CASE WHEN e.status = 'PENDING' THEN 0 ELSE 1 END,
                     e.apply_time DESC, e.id DESC
            """)
    List<ActivityEnrollmentVo> selectByActivity(@Param("activityId") Long activityId);
}
