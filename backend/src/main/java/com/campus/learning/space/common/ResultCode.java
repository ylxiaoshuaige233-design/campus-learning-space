package com.campus.learning.space.common;

import lombok.Getter;

/**
 * 统一返回码。业务码与 HTTP 状态码保持同一套语义，避免前端二次映射。
 */
@Getter
public enum ResultCode {

    SUCCESS(200, "操作成功"),
    BAD_REQUEST(400, "请求参数不合法"),
    UNAUTHORIZED(401, "未认证或凭证无效"),
    FORBIDDEN(403, "无权访问该资源"),
    NOT_FOUND(404, "请求的资源不存在"),
    CONFLICT(409, "资源状态冲突"),
    METHOD_NOT_ALLOWED(405, "请求方法不支持"),
    INTERNAL_ERROR(500, "服务器内部错误"),
    DATABASE_UNAVAILABLE(503, "数据库连接不可用");

    private final int code;
    private final String message;

    ResultCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
