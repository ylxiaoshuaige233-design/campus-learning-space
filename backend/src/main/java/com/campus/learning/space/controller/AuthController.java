package com.campus.learning.space.controller;

import com.campus.learning.space.common.LoginUserContext;
import com.campus.learning.space.common.Result;
import com.campus.learning.space.dto.LoginRequest;
import com.campus.learning.space.service.AuthService;
import com.campus.learning.space.vo.LoginUserVo;
import com.campus.learning.space.vo.LoginVo;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口。
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /**
     * 账号密码登录。
     */
    @PostMapping("/login")
    public Result<LoginVo> login(@Valid @RequestBody LoginRequest request) {
        return Result.success("登录成功", authService.login(request));
    }

    /**
     * 当前登录用户信息。
     *
     * 身份只来自 JwtAuthInterceptor 解析出的 JWT，
     * 不接受任何前端传入的 userId 参数。
     */
    @GetMapping("/me")
    public Result<LoginUserVo> me() {
        Long userId = LoginUserContext.getUserId();
        return Result.success(authService.getCurrentUser(userId));
    }
}
