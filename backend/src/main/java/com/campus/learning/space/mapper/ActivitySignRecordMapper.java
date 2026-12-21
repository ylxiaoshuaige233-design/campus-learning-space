package com.campus.learning.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.learning.space.entity.ActivitySignRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 活动签到结果数据访问。
 */
@Mapper
public interface ActivitySignRecordMapper extends BaseMapper<ActivitySignRecord> {

    @Select("""
            SELECT COUNT(*) FROM activity_sign_record sr
            INNER JOIN activity_sign_task st ON st.id = sr.sign_task_id
            WHERE st.activity_id = #{activityId}
            """)
    int countByActivity(@Param("activityId") Long activityId);
}
