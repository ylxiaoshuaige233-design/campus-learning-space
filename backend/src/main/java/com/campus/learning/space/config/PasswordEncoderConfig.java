package com.campus.learning.space.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 密码散列配置。
 *
 * 全站统一使用 BCrypt：散列结果自带随机盐，同一明文每次结果不同。
 * 后续注册、修改密码必须注入同一个 PasswordEncoder，不要另起算法。
 */
@Configuration
public class PasswordEncoderConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
