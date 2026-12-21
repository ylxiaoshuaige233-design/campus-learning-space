package com.campus.learning.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.learning.space.entity.CreditAction;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 信用处置数据访问。
 * 事件唯一处置由 uk_action_event 兜底。
 */
@Mapper
public interface CreditActionMapper extends BaseMapper<CreditAction> {

    @Select("SELECT * FROM credit_action WHERE event_id = #{eventId} FOR UPDATE")
    CreditAction selectByEventIdForUpdate(@Param("eventId") Long eventId);
}
