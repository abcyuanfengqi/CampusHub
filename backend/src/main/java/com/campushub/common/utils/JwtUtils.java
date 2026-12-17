package com.campushub.common.utils;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import com.campushub.common.security.TokenStateService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

@Component
public class JwtUtils {
    // 密钥来自 yml（yml 中再由环境变量 JWT_SECRET 覆盖）
    @Value("${jwt.secret:campushub-secret-key-2026-very-long-and-secure-key}")
    private String secret;

    @Value("${jwt.expire:7200000}")
    private Long expire;

    /**
     * 可选注入（单元测试直接 new JwtUtils() 时为 null，版本号按 0 处理）
     */
    @Autowired(required = false)
    private TokenStateService tokenStateService;

    //`getKey()` 是把 `secret` 字符串转成加密密钥
    private SecretKey getKey() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String generateToken(Long userId, String username, String role) {
        // 把 userId/username/role 塞进 claims，签名后生成字符串
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", userId);
        claims.put("username", username);
        claims.put("role", role);
        // tv：Token 版本号，修改密码后自增，旧 Token 自动失效
        claims.put("tv", tokenStateService == null ? 0L : tokenStateService.getTokenVersion(userId));
        
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expire);

        //创建密钥
        return Jwts.builder()
                .claims(claims)
                .issuedAt(now)
                .expiration(expiry)
                .signWith(getKey())
                .compact();
    }

    //检验密钥
    public Claims parseToken(String token) {
        return Jwts.parser()
                .verifyWith(getKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public Long getUserId(String token) {
        Claims claims = parseToken(token);
        return claims.get("userId", Long.class);
    }
}
