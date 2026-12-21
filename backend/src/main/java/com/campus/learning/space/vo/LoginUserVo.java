package com.campus.learning.space.vo;

import lombok.Data;

import java.util.List;

/**
 * 登录用户信息。字段取自 sys_user 与 sys_role，不包含 password_hash。
 */
@Data
public class LoginUserVo {

    private Long id;

    private String username;

    private String realName;

    private String userNo;

    private String phone;

    /** STUDENT / TEACHER / ADMIN */
    private String roleCode;

    private String roleName;

    /** 该角色拥有的权限编码，例如 seat:reserve */
    private List<String> permissions;
}
