package com.campus.learning.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.learning.space.entity.ActivityFeedback;
import com.campus.learning.space.vo.ActivityManageVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 活动反馈数据访问。
 */
@Mapper
public interface ActivityFeedbackMapper extends BaseMapper<ActivityFeedback> {

    @Select("""
            SELECT f.id, f.content, f.created_at,
                   u.real_name AS student_name, u.user_no AS student_no
            FROM activity_feedback f
            INNER JOIN sys_user u ON u.id = f.student_id
            WHERE f.activity_id = #{activityId}
            ORDER BY f.id DESC
            """)
    List<ActivityManageVo.FeedbackItem> selectByActivity(@Param("activityId") Long activityId);
}
