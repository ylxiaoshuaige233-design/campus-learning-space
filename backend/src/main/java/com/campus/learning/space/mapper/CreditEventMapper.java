package com.campus.learning.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.learning.space.entity.CreditEvent;
import org.apache.ibatis.annotations.Mapper;

/**
 * 信用事件数据访问。uk_credit_source 保证同一来源只生成一次事件。
 */
@Mapper
public interface CreditEventMapper extends BaseMapper<CreditEvent> {
}
