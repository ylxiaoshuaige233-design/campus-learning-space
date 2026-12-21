package com.campus.learning.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.learning.space.entity.SysUser;
import org.apache.ibatis.annotations.Mapper;

/**
 * sys_user 数据访问。
 */
@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {
}
