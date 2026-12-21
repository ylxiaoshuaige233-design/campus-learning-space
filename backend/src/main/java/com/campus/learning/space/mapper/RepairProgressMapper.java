package com.campus.learning.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.learning.space.entity.RepairProgress;
import org.apache.ibatis.annotations.Mapper;

/**
 * 报修进度 Mapper，进度只追加。
 */
@Mapper
public interface RepairProgressMapper extends BaseMapper<RepairProgress> {
}
