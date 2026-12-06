package com.campushub.common.security;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * 登录失败次数限制（防暴力破解）
 * <p>
 * 场景：不加限制时，攻击者可以用字典对 {@code /api/auth/login} 无限次尝试密码，
 * 一个 6 位纯数字密码几秒钟就能被穷举。
 * <p>
 * 方案：以用户名为粒度，在 Redis 里记一个计数器
 * <ul>
 *   <li>key: {@code auth:login:fail:{username}}</li>
 *   <li>value: 连续失败次数</li>
 *   <li>过期时间：第一次失败时设置 15 分钟，到点自动清零，不会永久锁死账号</li>
 * </ul>
 * 失败达到 {@link #MAX_FAIL_TIMES} 次即视为锁定，登录入口直接拒绝并提示剩余时间。
 * 登录成功则立刻删除计数器，正常用户几乎无感。
 * <p>
 * 之所以用 Redis 而不是本地 Map：应用多实例部署时，本地计数各算各的，起不到限制作用。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LoginAttemptService {

    /** 连续失败多少次触发锁定 */
    public static final int MAX_FAIL_TIMES = 5;

    /** 锁定窗口时长 */
    private static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    private static final String KEY_PREFIX = "auth:login:fail:";

    private final StringRedisTemplate redisTemplate;

    /**
     * 查询当前累计失败次数（不存在的 key 返回 0）
     */
    public int getFailTimes(String username) {
        String value = redisTemplate.opsForValue().get(KEY_PREFIX + username);
        if (!StringUtils.hasText(value)) {
            return 0;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            // 值被外部改动成非数字时按 0 处理，不要让脏数据把人锁死
            log.warn("登录失败计数值异常: key={}, value={}", KEY_PREFIX + username, value);
            return 0;
        }
    }

    /**
     * 是否已被锁定
     */
    public boolean isLocked(String username) {
        return getFailTimes(username) >= MAX_FAIL_TIMES;
    }

    /**
     * 记录一次失败，返回累计失败次数
     * <p>
     * 只有第一次失败时才设置过期时间：这样窗口是"从第一次失败起的 15 分钟"，
     * 而不是"最后一次失败后 15 分钟"，避免攻击者持续请求把窗口无限延长。
     */
    public int recordFailure(String username) {
        String key = KEY_PREFIX + username;
        Long times = redisTemplate.opsForValue().increment(key);
        if (times == null) {
            return 0;
        }
        if (times == 1L) {
            redisTemplate.expire(key, LOCK_DURATION);
        }
        return times.intValue();
    }

    /**
     * 登录成功后清除失败计数
     */
    public void clear(String username) {
        redisTemplate.delete(KEY_PREFIX + username);
    }

    /**
     * 剩余锁定时间（分钟，向上取整）；未锁定时返回 0
     */
    public long remainLockMinutes(String username) {
        Long seconds = redisTemplate.getExpire(KEY_PREFIX + username, TimeUnit.SECONDS);
        if (seconds == null || seconds <= 0) {
            return 0;
        }
        return (seconds + 59) / 60;
    }
}