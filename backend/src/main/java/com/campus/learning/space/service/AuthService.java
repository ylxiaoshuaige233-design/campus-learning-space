package com.campus.learning.space.service;

import com.campus.learning.space.dto.LoginRequest;
import com.campus.learning.space.vo.LoginUserVo;
import com.campus.learning.space.vo.LoginVo;

/**
 * 登录认证服务。
 */
public interface AuthService {

    /**
     * 账号密码登录，成功后签发 JWT。
     */
    LoginVo login(LoginRequest request);

    /**
     * 按当前登录身份查询用户信息。userId 只能来自后端解析的 JWT。
     */
    LoginUserVo getCurrentUser(Long userId);
}
