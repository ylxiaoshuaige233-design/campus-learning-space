package com.campus.learning.space.vo;

import lombok.Data;

/**
 * 登录成功返回。token 为 JWT，后续请求通过 Authorization: Bearer <token> 携带。
 */
@Data
public class LoginVo {

    private String token;

    /** 固定为 Bearer */
    private String tokenType;

    /** 有效期，单位秒 */
    private Long expiresIn;

    private LoginUserVo user;
}
