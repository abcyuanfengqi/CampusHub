package com.campushub;

import com.campushub.common.utils.JwtUtils;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

/**
 * JWT 工具单元测试
 */
class JwtUtilsTest {

    private JwtUtils jwtUtils;

    @BeforeEach
    void setUp() {
        jwtUtils = new JwtUtils();
        ReflectionTestUtils.setField(jwtUtils, "secret", "campushub-test-secret-key-2026-very-long-secure");
        ReflectionTestUtils.setField(jwtUtils, "expire", 7200000L);
    }

    @Test
    @DisplayName("生成 Token 非空且包含用户信息")
    void generatedTokenContainsUserClaims() {
        String token = jwtUtils.generateToken(1L, "student", "STUDENT");
        assertNotNull(token);
        assertFalse(token.isEmpty());
        Claims claims = jwtUtils.parseToken(token);
        assertEquals(1L, claims.get("userId", Long.class));
        assertEquals("student", claims.get("username", String.class));
        assertEquals("STUDENT", claims.get("role", String.class));
    }

    @Test
    @DisplayName("解析得到的用户 ID 正确")
    void parsedUserIdIsCorrect() {
        String token = jwtUtils.generateToken(42L, "admin", "ADMIN");
        assertEquals(42L, jwtUtils.getUserId(token));
    }

    @Test
    @DisplayName("无效 Token 解析抛异常")
    void invalidTokenThrows() {
        assertThrows(Exception.class, () -> jwtUtils.parseToken("invalid.token.value"));
    }
}