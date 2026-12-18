package com.campushub.modules.user.controller;

import com.campushub.common.exception.BusinessException;
import com.campushub.common.result.Result;
import com.campushub.common.result.ResultCode;
import com.campushub.common.security.TokenStateService;
import com.campushub.common.utils.JwtUtils;
import com.campushub.modules.user.dto.LoginDTO;
import com.campushub.modules.user.dto.RegisterDTO;
import com.campushub.modules.user.service.UserService;
import com.campushub.modules.user.vo.UserVO;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * 认证接口（登录/注册）
 * <p>
 * {@code @Valid} 让 DTO 上的校验注解生效：
 * 校验不通过时请求不会进入 Service，而是直接由 GlobalExceptionHandler 返回 400 + 提示语。
 */
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;
    private final JwtUtils jwtUtils;
    private final TokenStateService tokenStateService;

    @PostMapping("/login")
    public Result<UserVO> login(@Valid @RequestBody LoginDTO dto) {
        return Result.success(userService.login(dto));
    }

    @PostMapping("/register")
    public Result<UserVO> register(@Valid @RequestBody RegisterDTO dto) {
        return Result.success(userService.register(dto));
    }

    /** 刷新 Token：携带仍在有效期内的旧 Token 换取新的 2 小时令牌（需求规格 5.2 JWT 支持刷新） */
    @PostMapping("/refresh")
    public Result<Map<String, Object>> refresh(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            throw new BusinessException("缺少令牌，无法刷新");
        }
        Claims claims;
        try {
            claims = jwtUtils.parseToken(header.substring(7));
        } catch (Exception e) {
            throw new BusinessException(ResultCode.UNAUTHORIZED.getCode(), "令牌无效或已过期，请重新登录");
        }
        Number uid = claims.get("userId", Number.class);
        if (uid == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED.getCode(), "令牌无效，请重新登录");
        }
        Long userId = uid.longValue();
        // 与 JwtAuthInterceptor 保持一致：被禁用账号不允许续期
        if (tokenStateService.isDisabled(userId)) {
            throw new BusinessException(ResultCode.UNAUTHORIZED.getCode(), "账号已被禁用，请联系管理员");
        }
        // 修改密码后旧 Token 版本作废，禁止用旧 Token 刷新续命
        Number tv = claims.get("tv", Number.class);
        long tokenVersion = tv == null ? 0L : tv.longValue();
        if (tokenVersion != tokenStateService.getTokenVersion(userId)) {
            throw new BusinessException(ResultCode.UNAUTHORIZED.getCode(), "登录状态已失效（密码已修改），请重新登录");
        }
        String username = claims.get("username", String.class);
        // 角色以 Redis 覆盖值为准（管理员改角色/社长升降级后即时生效）
        String role = tokenStateService.getRoleOverride(userId);
        if (role == null) {
            role = claims.get("role", String.class);
        }
        String token = jwtUtils.generateToken(userId, username, role);
        Map<String, Object> data = new HashMap<>();
        data.put("token", token);
        return Result.success(data);
    }
}
