package com.campus.learning.space.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 权限点数据访问。登录时按角色查出可用的权限编码，避免为两张关联表各建一个实体。
 */
@Mapper
public interface SysPermissionMapper {

    /**
     * 查询某角色拥有的全部权限编码。
     */
    @Select("""
            SELECT p.perm_code
            FROM sys_permission p
            INNER JOIN sys_role_permission rp ON rp.permission_id = p.id
            WHERE rp.role_id = #{roleId}
            ORDER BY p.perm_code
            """)
    List<String> selectPermCodesByRoleId(@Param("roleId") Long roleId);
}
