package com.campus.learning.space.common;

/**
 * 从 JWT 解析出的当前登录身份。
 * 只保留请求上下文需要的最小字段，业务接口不应再从前端参数读取 userId。
 */
public record AuthUser(Long userId, String username, String roleCode) {
}
