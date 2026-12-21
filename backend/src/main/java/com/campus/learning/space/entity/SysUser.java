package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 登录账号，对应表 sys_user。
 * 字段与 sql/02_create_tables.sql 中的定义保持一致。
 */
@Data
@TableName("sys_user")
public class SysUser {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 登录名，唯一 */
    private String username;

    /** BCrypt 散列结果，禁止对外输出 */
    private String passwordHash;

    /** 姓名 */
    private String realName;

    /** 学号或工号，唯一 */
    private String userNo;

    /** 手机号，可空 */
    private String phone;

    /** 角色主键，关联 sys_role.id */
    private Long roleId;

    /** ENABLED / DISABLED */
    private String status;

    /** 创建时间，由数据库默认值写入 */
    private LocalDateTime createdAt;

    /** 更新时间，由数据库 ON UPDATE 维护 */
    private LocalDateTime updatedAt;
}
