package com.campushub;

import com.campushub.common.security.LoginAttemptService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 登录失败限流单元测试
 * <p>
 * 用 Mock 的 StringRedisTemplate 验证计数、过期、清空三件事的调用是否正确。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class LoginAttemptServiceTest {

    @Mock StringRedisTemplate redisTemplate;
    @Mock ValueOperations<String, String> valueOperations;

    private LoginAttemptService service;

    @BeforeEach
    void setUp() {
        service = new LoginAttemptService(redisTemplate);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    @Test
    void 首次失败应设置十五分钟过期() {
        when(valueOperations.increment(anyString())).thenReturn(1L);

        int times = service.recordFailure("admin");

        assertEquals(1, times);
        // 只有第一次失败才设 TTL，避免攻击者持续请求把锁窗口无限延长
        verify(redisTemplate, times(1)).expire(eq("auth:login:fail:admin"), eq(Duration.ofMinutes(15)));
    }

    @Test
    void 非首次失败不应重置过期时间() {
        when(valueOperations.increment(anyString())).thenReturn(3L);

        service.recordFailure("admin");

        verify(redisTemplate, never()).expire(anyString(), any(Duration.class));
    }

    @Test
    void 失败达到五次应判定锁定() {
        when(valueOperations.get("auth:login:fail:admin")).thenReturn("5");

        assertTrue(service.isLocked("admin"));
    }

    @Test
    void 失败四次未达阈值不应锁定() {
        when(valueOperations.get("auth:login:fail:admin")).thenReturn("4");

        assertFalse(service.isLocked("admin"));
    }

    @Test
    void 没有失败记录应视为未锁定() {
        when(valueOperations.get(anyString())).thenReturn(null);

        assertFalse(service.isLocked("nobody"));
    }

    @Test
    void 计数被写成脏数据时按未锁定处理() {
        when(valueOperations.get(anyString())).thenReturn("not-a-number");

        assertFalse(service.isLocked("admin"));
    }

    @Test
    void 登录成功应清除计数() {
        service.clear("admin");

        verify(redisTemplate, times(1)).delete("auth:login:fail:admin");
    }

    @Test
    void 剩余锁定时间应向分钟向上取整() {
        when(redisTemplate.getExpire(anyString(), any(TimeUnit.class))).thenReturn(61L);

        assertEquals(2, service.remainLockMinutes("admin"));
    }
}