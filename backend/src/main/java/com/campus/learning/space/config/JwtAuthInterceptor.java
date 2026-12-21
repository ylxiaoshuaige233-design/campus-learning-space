package com.campus.learning.space.config;

import com.campus.learning.space.common.AuthUser;
import com.campus.learning.space.common.JwtTokenProvider;
import com.campus.learning.space.common.LoginUserContext;
import com.campus.learning.space.common.Result;
import com.campus.learning.space.common.ResultCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;

/**
 * JWT 请求鉴权拦截器。
 *
 * 校验 Authorization: Bearer <JWT> 的格式、签名与有效期；
 * 校验通过后把身份写入 {@link LoginUserContext}，供后续业务接口读取。
 * 校验失败直接输出统一的 401 JSON，不进入 Controller。
 *
 * 选择 HandlerInterceptor 而不是引入 Spring Security：
 * 当前工程只使用 spring-security-crypto 做密码散列，没有安全过滤链，
 * 用 MVC 拦截器改动最小，也便于后续按角色做细粒度校验。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthInterceptor implements HandlerInterceptor {

    private static final String AUTH_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenProvider jwtTokenProvider;
    private final ObjectMapper objectMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // 跨域预检请求不带业务凭证，直接放行，由 CORS 配置处理
        if (CorsUtils.isPreFlightRequest(request)) {
            return true;
        }

        String header = request.getHeader(AUTH_HEADER);
        if (header == null || header.isBlank()) {
            return reject(response, request, "未登录，请先登录");
        }
        if (!header.startsWith(BEARER_PREFIX)) {
            return reject(response, request, "认证格式错误，应为 Authorization: Bearer <token>");
        }

        String token = header.substring(BEARER_PREFIX.length()).trim();
        if (token.isEmpty()) {
            return reject(response, request, "未登录，请先登录");
        }

        try {
            AuthUser authUser = jwtTokenProvider.parseToken(token);
            LoginUserContext.set(authUser);
            return true;
        } catch (ExpiredJwtException ex) {
            return reject(response, request, "登录已过期，请重新登录");
        } catch (JwtException | IllegalArgumentException ex) {
            return reject(response, request, "凭证无效，请重新登录");
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        // 线程池会复用线程，请求结束必须清理，避免身份串到下一个请求
        LoginUserContext.clear();
    }

    /**
     * 输出统一结构的 401 响应，并终止请求。
     */
    private boolean reject(HttpServletResponse response, HttpServletRequest request, String message) throws Exception {
        log.warn("鉴权失败: {} {}, reason={}", request.getMethod(), request.getRequestURI(), message);
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(objectMapper.writeValueAsString(
                Result.failure(ResultCode.UNAUTHORIZED, message)));
        return false;
    }
}
