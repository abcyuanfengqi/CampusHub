package com.campushub.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Spring Security 配置
 * 认证与授权：JWT 拦截器（JwtAuthInterceptor）负责 Token 校验，
 * 本配置负责白名单放行、无状态会话与密码编码器（ADR-005）
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        // 带盐 BCrypt，强度 10（默认）；替代不安全的无盐 MD5
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            // 关闭CSRF（前后端分离架构）
            .csrf(csrf -> csrf.disable())
            // 无状态会话（JWT认证）
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            // 请求授权
            .authorizeHttpRequests(auth -> auth
                // 放行认证与健康检查接口
                .requestMatchers("/api/auth/**", "/api/system/**", "/auth/**", "/system/**").permitAll()
                // 放行Swagger文档
                .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                // 其余接口由 JwtAuthInterceptor 校验
                .anyRequest().permitAll()
            );
        return http.build();
    }
}