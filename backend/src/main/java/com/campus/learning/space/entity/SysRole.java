package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 角色，对应表 sys_role。当前固定三种：STUDENT / TEACHER / ADMIN。
 */
@Data
@TableName("sys_role")
public class SysRole {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** STUDENT / TEACHER / ADMIN */
    private String roleCode;

    /** 显示名称 */
    private String roleName;
}
