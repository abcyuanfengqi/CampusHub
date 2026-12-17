package com.campushub.common.interceptor;

import com.campushub.common.security.TokenStateService;
import com.campushub.common.utils.JwtUtils;
import com.campushub.common.utils.UserContext;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * JWT 认证拦截器
 * 从 Authorization: Bearer xxx 中解析 Token，填充 UserContext
 * 未携带或无效 Token 时返回 401
 * <p>
 * 除验签外还会查询 Redis 中的登录态辅助状态（{@link TokenStateService}）：
 * 被禁用账号立即失效、改密后旧 Token 失效、管理员改角色即时生效。
 */
@Component
@RequiredArgsConstructor
public class JwtAuthInterceptor implements HandlerInterceptor {

    private final JwtUtils jwtUtils;
    private final TokenStateService tokenStateService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // 放行 OPTIONS 预检
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String authHeader = request.getHeader("Authorization");
        if (!StringUtils.hasText(authHeader) || !authHeader.startsWith("Bearer ")) {
            write401(response, "未登录，请先登录");
            return false;
        }
        String token = authHeader.substring(7);
        try {
            Claims claims = jwtUtils.parseToken(token);
            Long userId = claims.get("userId", Long.class);
            String username = claims.get("username", String.class);
            String role = claims.get("role", String.class);
            // 1. 账号被管理员禁用 → 旧 Token 立即作废
            if (tokenStateService.isDisabled(userId)) {
                write401(response, "账号已被禁用，请联系管理员");
                return false;
            }
            // 2. 修改密码后 Token 版本号自增，旧 Token 的 tv 与当前版本不一致 → 失效
            Long tv = claims.get("tv", Long.class);
            long tokenVersion = tv == null ? 0L : tv;
            if (tokenVersion != tokenStateService.getTokenVersion(userId)) {
                write401(response, "密码已修改，请重新登录");
                return false;
            }
            // 3. 角色被管理员调整过 → 以最新角色为准
            String overrideRole = tokenStateService.getRoleOverride(userId);
            if (StringUtils.hasText(overrideRole)) {
                role = overrideRole;
            }
            UserContext.set(userId, username, role);
            return true;
        } catch (ExpiredJwtException e) {
            // 过期和"伪造/损坏"要给用户不同提示：前者重新登录就好，后者可能是密钥变了或被人改过
            write401(response, "登录已过期，请重新登录");
            return false;
        } catch (Exception e) {
            write401(response, "Token 无效，请重新登录");
            return false;
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        UserContext.clear();
    }

    private void write401(HttpServletResponse response, String message) throws Exception {
        response.setStatus(401);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"code\":401,\"message\":\"" + message + "\",\"data\":null}");
    }
}
