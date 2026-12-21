package com.campus.learning.space.common;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * JWT 签发工具。
 *
 * 密钥优先取环境变量 JWT_SECRET；未配置时启动生成随机密钥，
 * 仅适合开发期，重启后旧令牌会失效。生产环境必须配置固定密钥。
 */
@Slf4j
@Component
public class JwtTokenProvider {

    private final SecretKey secretKey;
    private final long expireMillis;
    private final String issuer;

    public JwtTokenProvider(@Value("${jwt.secret:}") String secret,
                            @Value("${jwt.expire-minutes:120}") long expireMinutes,
                            @Value("${jwt.issuer:campus-learning-space}") String issuer) {
        this.secretKey = buildKey(secret);
        this.expireMillis = expireMinutes * 60_000L;
        this.issuer = issuer;
    }

    /**
     * 签发访问令牌。只放账号标识和角色，不放密码等敏感信息。
     */
    public String createToken(Long userId, String username, String roleCode) {
        Instant now = Instant.now();
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .issuer(issuer)
                .subject(String.valueOf(userId))
                .claim("username", username)
                .claim("role", roleCode)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusMillis(expireMillis)))
                .signWith(secretKey)
                .compact();
    }

    /**
     * 校验并解析令牌，返回当前登录身份。
     *
     * 签名错误、令牌过期、格式非法都会由 jjwt 抛出异常，由调用方统一转成 401。
     */
    public AuthUser parseToken(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(secretKey)
                .requireIssuer(issuer)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        String subject = claims.getSubject();
        String username = claims.get("username", String.class);
        String role = claims.get("role", String.class);
        if (subject == null || username == null || role == null) {
            throw new IllegalArgumentException("令牌缺少必要字段");
        }
        return new AuthUser(Long.valueOf(subject), username, role);
    }

    /**
     * 令牌有效期，单位秒。
     */
    public long getExpiresInSeconds() {
        return expireMillis / 1000L;
    }

    private SecretKey buildKey(String secret) {
        if (secret == null || secret.isBlank()) {
            log.warn("未配置 JWT_SECRET，已生成随机密钥；应用重启后已签发的令牌全部失效。生产环境请配置固定密钥");
            return Jwts.SIG.HS256.key().build();
        }
        // 统一做一次 SHA-256，保证任意长度的密钥都能得到 256 位密钥，避免弱密钥异常
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.UTF_8));
            return Keys.hmacShaKeyFor(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("当前 JDK 不支持 SHA-256，无法初始化 JWT 密钥", ex);
        }
    }
}
