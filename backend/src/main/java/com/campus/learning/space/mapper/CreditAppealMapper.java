package com.campus.learning.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.learning.space.entity.CreditAppeal;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 信用申诉数据访问。
 * 事件唯一申诉由 uk_appeal_event 兜底。
 */
@Mapper
public interface CreditAppealMapper extends BaseMapper<CreditAppeal> {

    @Select("SELECT * FROM credit_appeal WHERE id = #{id} FOR UPDATE")
    CreditAppeal selectByIdForUpdate(@Param("id") Long id);
}
