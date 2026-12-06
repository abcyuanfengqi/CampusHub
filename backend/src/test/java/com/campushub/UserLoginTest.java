package com.campushub;

import com.campushub.common.exception.BusinessException;
import com.campushub.common.security.LoginAttemptService;
import com.campushub.common.utils.JwtUtils;
import com.campushub.modules.user.dto.LoginDTO;
import com.campushub.modules.user.entity.User;
import com.campushub.modules.user.mapper.UserMapper;
import com.campushub.modules.user.service.impl.UserServiceImpl;
import com.campushub.modules.user.vo.UserVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.util.DigestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 登录流程单元测试（限流接入 + 成功路径）
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class UserLoginTest {

    @Mock UserMapper userMapper;
    @Mock JwtUtils jwtUtils;
    @Mock LoginAttemptService loginAttemptService;

    private UserServiceImpl userService;

    @BeforeEach
    void setUp() {
        userService = new UserServiceImpl(userMapper, jwtUtils, loginAttemptService);
        when(jwtUtils.generateToken(anyLong(), anyString(), anyString())).thenReturn("mock-token");
    }

    private LoginDTO dto(String username, String password) {
        LoginDTO d = new LoginDTO();
        d.setUsername(username);
        d.setPassword(password);
        return d;
    }

    private User user(String username, String rawPassword, int status) {
        User u = new User();
        u.setId(1L);
        u.setUsername(username);
        u.setPassword(DigestUtils.md5DigestAsHex(rawPassword.getBytes()));
        u.setNickname("管理员");
        u.setRole("ADMIN");
        u.setStatus(status);
        return u;
    }

    @Test
    void 账号已锁定时直接拒绝且不查数据库() {
        when(loginAttemptService.isLocked("admin")).thenReturn(true);
        when(loginAttemptService.remainLockMinutes("admin")).thenReturn(9L);

        BusinessException e = assertThrows(BusinessException.class,
                () -> userService.login(dto("admin", "123456")));

        assertTrue(e.getMessage().contains("9 分钟"));
        // 锁定时不应再打数据库，避免暴力破解给库造成压力
        verify(userMapper, never()).selectOne(any());
    }

    @Test
    void 密码正确时返回Token并清除失败计数() {
        when(loginAttemptService.isLocked("admin")).thenReturn(false);
        when(userMapper.selectOne(any())).thenReturn(user("admin", "123456", 1));

        UserVO vo = userService.login(dto("admin", "123456"));

        assertEquals("mock-token", vo.getToken());
        assertEquals("ADMIN", vo.getRole());
        verify(loginAttemptService, times(1)).clear("admin");
        verify(loginAttemptService, never()).recordFailure(anyString());
    }

    @Test
    void 密码错误时累计失败次数并提示剩余次数() {
        when(loginAttemptService.isLocked("admin")).thenReturn(false);
        when(userMapper.selectOne(any())).thenReturn(user("admin", "123456", 1));
        when(loginAttemptService.recordFailure("admin")).thenReturn(1);

        BusinessException e = assertThrows(BusinessException.class,
                () -> userService.login(dto("admin", "wrong-pass")));

        assertTrue(e.getMessage().contains("还可尝试 4 次"));
        verify(loginAttemptService, times(1)).recordFailure("admin");
    }

    @Test
    void 失败次数达到上限时提示锁定() {
        when(loginAttemptService.isLocked("admin")).thenReturn(false);
        when(userMapper.selectOne(any())).thenReturn(user("admin", "123456", 1));
        when(loginAttemptService.recordFailure("admin")).thenReturn(5);

        BusinessException e = assertThrows(BusinessException.class,
                () -> userService.login(dto("admin", "wrong-pass")));

        assertTrue(e.getMessage().contains("锁定"));
    }

    @Test
    void 用户名不存在时不泄露账号是否存在() {
        when(loginAttemptService.isLocked("ghost")).thenReturn(false);
        when(userMapper.selectOne(any())).thenReturn(null);
        when(loginAttemptService.recordFailure("ghost")).thenReturn(1);

        BusinessException e = assertThrows(BusinessException.class,
                () -> userService.login(dto("ghost", "123456")));

        // 文案与"密码错误"完全一致，攻击者无法据此判断账号是否注册过
        assertTrue(e.getMessage().startsWith("用户名或密码错误"));
        assertFalse(e.getMessage().contains("不存在"));
    }

    @Test
    void 账号被禁用时提示禁用() {
        when(loginAttemptService.isLocked("admin")).thenReturn(false);
        when(userMapper.selectOne(any())).thenReturn(user("admin", "123456", 0));

        BusinessException e = assertThrows(BusinessException.class,
                () -> userService.login(dto("admin", "123456")));

        assertTrue(e.getMessage().contains("禁用"));
    }
}