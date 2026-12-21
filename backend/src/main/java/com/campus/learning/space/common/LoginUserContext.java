package com.campus.learning.space.common;

/**
 * 当前请求的登录用户上下文。
 *
 * 由 JwtAuthInterceptor 在请求进入时写入，请求结束时清理，
 * 后续业务接口通过 {@link #get()} 获取身份，不接受前端传入 userId。
 */
public final class LoginUserContext {

    private static final ThreadLocal<AuthUser> HOLDER = new ThreadLocal<>();

    private LoginUserContext() {
    }

    public static void set(AuthUser user) {
        HOLDER.set(user);
    }

    public static AuthUser get() {
        return HOLDER.get();
    }

    /**
     * 当前登录用户主键；未登录时返回 null。
     */
    public static Long getUserId() {
        AuthUser user = HOLDER.get();
        return user == null ? null : user.userId();
    }

    public static void clear() {
        HOLDER.remove();
    }
}
