package com.campushub.common.security;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.Date;

/**
 * 登录态辅助状态（Redis）：补齐无状态 JWT 的"改动不生效"短板
 * <ul>
 *   <li>{@code auth:user:disabled:{id}} —— 管理员禁用账号后，已签发的旧 Token 立即失效；</li>
 *   <li>{@code auth:user:role:{id}}     —— 管理员调整角色（或审批通过社团自动升级为社长）后，
 *       无需重新登录即可按新角色鉴权；</li>
 *   <li>{@code auth:user:tokenver:{id}} —— Token 版本号：用户修改密码后自增，
 *       旧 Token 内的 tv 与当前版本不一致即判定失效（不依赖时间戳，避免同一秒内签发的边界漏判）。</li>
 * </ul>
 * 所有 key 的 TTL 与 JWT 有效期一致，到期自动清理，不会无限增长。
 * 容错：Redis 异常时全部降级为"无附加状态"，不影响正常鉴权（只记 warn 日志）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TokenStateService {

    private static final String DISABLED_PREFIX = "auth:user:disabled:";
    private static final String ROLE_PREFIX = "auth:user:role:";
    private static final String TOKEN_VERSION_PREFIX = "auth:user:tokenver:";

    private final StringRedisTemplate redisTemplate;

    @Value("${jwt.expire:7200000}")
    private long jwtExpireMillis;

    private Duration ttl() {
        // 比 Token 有效期多留 1 分钟，保证覆盖最后一秒签发的 Token
        return Duration.ofMillis(jwtExpireMillis + 60_000L);
    }

    /* ---------- 禁用 / 启用 ---------- */

    public void disable(Long userId) {
        try {
            redisTemplate.opsForValue().set(DISABLED_PREFIX + userId, "1", ttl());
        } catch (Exception e) {
            log.warn("写入禁用状态失败: userId={}, error={}", userId, e.getMessage());
        }
    }

    public void enable(Long userId) {
        try {
            redisTemplate.delete(DISABLED_PREFIX + userId);
        } catch (Exception e) {
            log.warn("清除禁用状态失败: userId={}, error={}", userId, e.getMessage());
        }
    }

    public boolean isDisabled(Long userId) {
        if (userId == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(DISABLED_PREFIX + userId));
        } catch (Exception e) {
            log.warn("读取禁用状态失败: userId={}, error={}", userId, e.getMessage());
            return false;
        }
    }

    /* ---------- 角色变更即时生效 ---------- */

    public void overrideRole(Long userId, String role) {
        try {
            redisTemplate.opsForValue().set(ROLE_PREFIX + userId, role, ttl());
        } catch (Exception e) {
            log.warn("写入角色覆盖失败: userId={}, error={}", userId, e.getMessage());
        }
    }

    /** 返回覆盖后的角色；无覆盖时返回 null（继续使用 Token 内的角色） */
    public String getRoleOverride(Long userId) {
        if (userId == null) {
            return null;
        }
        try {
            String role = redisTemplate.opsForValue().get(ROLE_PREFIX + userId);
            return StringUtils.hasText(role) ? role : null;
        } catch (Exception e) {
            log.warn("读取角色覆盖失败: userId={}, error={}", userId, e.getMessage());
            return null;
        }
    }

    /* ---------- 修改密码后旧 Token 失效（Token 版本号） ---------- */

    /** 当前 Token 版本号（无记录时为 0） */
    public long getTokenVersion(Long userId) {
        if (userId == null) {
            return 0L;
        }
        try {
            String value = redisTemplate.opsForValue().get(TOKEN_VERSION_PREFIX + userId);
            if (!StringUtils.hasText(value)) {
                return 0L;
            }
            return Long.parseLong(value);
        } catch (Exception e) {
            log.warn("读取 Token 版本号失败: userId={}, error={}", userId, e.getMessage());
            return 0L;
        }
    }

    /** 版本号 +1：此前签发的所有 Token（tv 较旧）立即作废 */
    public void bumpTokenVersion(Long userId) {
        if (userId == null) {
            return;
        }
        try {
            String key = TOKEN_VERSION_PREFIX + userId;
            redisTemplate.opsForValue().increment(key);
            redisTemplate.expire(key, ttl());
        } catch (Exception e) {
            log.warn("递增 Token 版本号失败: userId={}, error={}", userId, e.getMessage());
        }
    }
}