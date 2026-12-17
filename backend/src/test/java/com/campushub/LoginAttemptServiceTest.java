package com.campushub;

import com.campushub.common.security.LoginAttemptService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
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
 * 登录失败限流单元测试：计数、过期、清空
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
    @DisplayName("首次失败应设置十五分钟过期")
    void firstFailureSetsFifteenMinuteTtl() {
        when(valueOperations.increment(anyString())).thenReturn(1L);
        int times = service.recordFailure("admin");
        assertEquals(1, times);
        verify(redisTemplate, times(1)).expire(eq("auth:login:fail:admin"), eq(Duration.ofMinutes(15)));
    }

    @Test
    @DisplayName("非首次失败不应重置过期时间")
    void subsequentFailureDoesNotResetTtl() {
        when(valueOperations.increment(anyString())).thenReturn(3L);
        service.recordFailure("admin");
        verify(redisTemplate, never()).expire(anyString(), any(Duration.class));
    }

    @Test
    @DisplayName("失败达到五次应判定锁定")
    void fiveFailuresLocksAccount() {
        when(valueOperations.get("auth:login:fail:admin")).thenReturn("5");
        assertTrue(service.isLocked("admin"));
    }

    @Test
    @DisplayName("失败四次未达阈值不应锁定")
    void fourFailuresDoesNotLock() {
        when(valueOperations.get("auth:login:fail:admin")).thenReturn("4");
        assertFalse(service.isLocked("admin"));
    }

    @Test
    @DisplayName("没有失败记录应视为未锁定")
    void noRecordMeansNotLocked() {
        when(valueOperations.get(anyString())).thenReturn(null);
        assertFalse(service.isLocked("nobody"));
    }

    @Test
    @DisplayName("计数被写成脏数据时按未锁定处理")
    void dirtyCountTreatedAsNotLocked() {
        when(valueOperations.get(anyString())).thenReturn("not-a-number");
        assertFalse(service.isLocked("admin"));
    }

    @Test
    @DisplayName("登录成功应清除计数")
    void clearOnSuccessfulLogin() {
        service.clear("admin");
        verify(redisTemplate, times(1)).delete("auth:login:fail:admin");
    }

    @Test
    @DisplayName("剩余锁定时间应向分钟向上取整")
    void remainingLockMinutesCeil() {
        when(redisTemplate.getExpire(anyString(), any(TimeUnit.class))).thenReturn(61L);
        assertEquals(2, service.remainLockMinutes("admin"));
    }
}