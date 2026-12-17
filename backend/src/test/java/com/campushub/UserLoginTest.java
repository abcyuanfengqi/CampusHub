package com.campushub;

import com.campushub.common.exception.BusinessException;
import com.campushub.common.security.LoginAttemptService;
import com.campushub.common.security.TokenStateService;
import com.campushub.common.utils.JwtUtils;
import com.campushub.common.utils.UserContext;
import com.campushub.modules.user.dto.LoginDTO;
import com.campushub.modules.user.dto.RegisterDTO;
import com.campushub.modules.user.entity.User;
import com.campushub.modules.user.mapper.UserMapper;
import com.campushub.modules.user.service.impl.UserServiceImpl;
import com.campushub.modules.user.vo.UserVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.util.DigestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 登录/注册单元测试：限流接入、BCrypt 密码、旧 MD5 平滑升级、UserVO 脱敏
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class UserLoginTest {

    @Mock UserMapper userMapper;
    @Mock JwtUtils jwtUtils;
    @Mock LoginAttemptService loginAttemptService;
    @Mock TokenStateService tokenStateService;

    private PasswordEncoder passwordEncoder;
    private UserServiceImpl userService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        userService = new UserServiceImpl(userMapper, jwtUtils, loginAttemptService, passwordEncoder, tokenStateService);
        when(jwtUtils.generateToken(anyLong(), anyString(), anyString())).thenReturn("mock-token");
    }

    private LoginDTO dto(String username, String password) {
        LoginDTO d = new LoginDTO();
        d.setUsername(username);
        d.setPassword(password);
        return d;
    }

    /** 旧版无盐 MD5 存储的用户 */
    private User md5User(String username, String rawPassword, int status) {
        User u = new User();
        u.setId(1L);
        u.setUsername(username);
        u.setPassword(DigestUtils.md5DigestAsHex(rawPassword.getBytes()));
        u.setNickname("管理员");
        u.setRole("ADMIN");
        u.setStatus(status);
        return u;
    }

    /** BCrypt 存储的用户 */
    private User bcryptUser(String username, String rawPassword, int status) {
        User u = md5User(username, rawPassword, status);
        u.setPassword(passwordEncoder.encode(rawPassword));
        return u;
    }

    @Test
    @DisplayName("账号已锁定时直接拒绝且不查数据库")
    void lockedAccountRejectedWithoutDbQuery() {
        when(loginAttemptService.isLocked("admin")).thenReturn(true);
        when(loginAttemptService.remainLockMinutes("admin")).thenReturn(9L);

        BusinessException e = assertThrows(BusinessException.class,
                () -> userService.login(dto("admin", "123456")));

        assertTrue(e.getMessage().contains("9 分钟"));
        verify(userMapper, never()).selectOne(any());
    }

    @Test
    @DisplayName("BCrypt 密码正确时返回 Token 并清除失败计数")
    void bcryptLoginSuccessReturnsToken() {
        when(loginAttemptService.isLocked("admin")).thenReturn(false);
        when(userMapper.selectOne(any())).thenReturn(bcryptUser("admin", "123456", 1));

        UserVO vo = userService.login(dto("admin", "123456"));

        assertEquals("mock-token", vo.getToken());
        assertEquals("ADMIN", vo.getRole());
        verify(loginAttemptService, times(1)).clear("admin");
        verify(loginAttemptService, never()).recordFailure(anyString());
    }

    @Test
    @DisplayName("旧 MD5 账号登录成功后自动升级为 BCrypt")
    void legacyMd5AccountUpgradedToBcryptAfterLogin() {
        when(loginAttemptService.isLocked("admin")).thenReturn(false);
        User legacy = md5User("admin", "123456", 1);
        when(userMapper.selectOne(any())).thenReturn(legacy);

        UserVO vo = userService.login(dto("admin", "123456"));

        assertEquals("mock-token", vo.getToken());
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userMapper, times(1)).updateById(captor.capture());
        assertTrue(captor.getValue().getPassword().startsWith("$2"));
        assertTrue(passwordEncoder.matches("123456", captor.getValue().getPassword()));
    }

    @Test
    @DisplayName("密码错误时累计失败次数并提示剩余次数")
    void wrongPasswordCountsFailure() {
        when(loginAttemptService.isLocked("admin")).thenReturn(false);
        when(userMapper.selectOne(any())).thenReturn(bcryptUser("admin", "123456", 1));
        when(loginAttemptService.recordFailure("admin")).thenReturn(1);

        BusinessException e = assertThrows(BusinessException.class,
                () -> userService.login(dto("admin", "wrong-pass")));

        assertTrue(e.getMessage().contains("还可尝试 4 次"));
        verify(loginAttemptService, times(1)).recordFailure("admin");
    }

    @Test
    @DisplayName("失败次数达到上限时提示锁定")
    void failureLimitShowsLockMessage() {
        when(loginAttemptService.isLocked("admin")).thenReturn(false);
        when(userMapper.selectOne(any())).thenReturn(bcryptUser("admin", "123456", 1));
        when(loginAttemptService.recordFailure("admin")).thenReturn(5);

        BusinessException e = assertThrows(BusinessException.class,
                () -> userService.login(dto("admin", "wrong-pass")));

        assertTrue(e.getMessage().contains("锁定"));
    }

    @Test
    @DisplayName("用户名不存在时不泄露账号是否存在")
    void unknownUsernameDoesNotLeakExistence() {
        when(loginAttemptService.isLocked("ghost")).thenReturn(false);
        when(userMapper.selectOne(any())).thenReturn(null);
        when(loginAttemptService.recordFailure("ghost")).thenReturn(1);

        BusinessException e = assertThrows(BusinessException.class,
                () -> userService.login(dto("ghost", "123456")));

        assertTrue(e.getMessage().startsWith("用户名或密码错误"));
        assertFalse(e.getMessage().contains("不存在"));
    }

    @Test
    @DisplayName("账号被禁用时提示禁用")
    void disabledAccountRejected() {
        when(loginAttemptService.isLocked("admin")).thenReturn(false);
        when(userMapper.selectOne(any())).thenReturn(bcryptUser("admin", "123456", 0));

        BusinessException e = assertThrows(BusinessException.class,
                () -> userService.login(dto("admin", "123456")));

        assertTrue(e.getMessage().contains("禁用"));
    }

    @Test
    @DisplayName("注册时密码使用 BCrypt 存储，不落明文/无盐哈希")
    void registerStoresBcryptPassword() {
        when(userMapper.selectCount(any())).thenReturn(0L);
        RegisterDTO dto = new RegisterDTO();
        dto.setUsername("S26051421");
        dto.setPassword("123456");
        dto.setNickname("杜锦超");

        userService.register(dto);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userMapper, times(1)).insert(captor.capture());
        String stored = captor.getValue().getPassword();
        assertTrue(stored.startsWith("$2"));
        assertTrue(passwordEncoder.matches("123456", stored));
        assertNotEquals("123456", stored);
    }

    @Test
    @DisplayName("修改密码后 Token 版本号自增，旧 Token 自动作废")
    void changePasswordBumpsTokenVersion() {
        when(userMapper.selectById(1L)).thenReturn(bcryptUser("admin", "123456", 1));
        UserContext.set(1L, "admin", "ADMIN");
        try {
            userService.changePassword("123456", "654321");
            verify(tokenStateService, times(1)).bumpTokenVersion(1L);
        } finally {
            UserContext.clear();
        }
    }

    @Test
    @DisplayName("新密码不能与原密码相同")
    void changePasswordRejectsSamePassword() {
        when(userMapper.selectById(1L)).thenReturn(bcryptUser("admin", "123456", 1));
        UserContext.set(1L, "admin", "ADMIN");
        try {
            assertThrows(BusinessException.class, () -> userService.changePassword("123456", "123456"));
            verify(tokenStateService, never()).bumpTokenVersion(anyLong());
        } finally {
            UserContext.clear();
        }
    }

    @Test
    @DisplayName("管理员不能修改自己的角色，防止误操作锁死后台")
    void adminCannotChangeOwnRole() {
        UserContext.set(1L, "admin", "ADMIN");
        try {
            assertThrows(BusinessException.class, () -> userService.changeRole(1L, "STUDENT"));
            verify(userMapper, never()).updateById(any());
        } finally {
            UserContext.clear();
        }
    }

    @Test
    @DisplayName("禁用用户后写入 Redis 禁用标记，旧 Token 立即失效")
    void disableUserWritesTokenState() {
        User u = bcryptUser("student1", "123456", 1);
        u.setId(2L);
        when(userMapper.selectById(2L)).thenReturn(u);
        UserContext.set(1L, "admin", "ADMIN");
        try {
            userService.changeStatus(2L, 0);
            verify(tokenStateService, times(1)).disable(2L);
        } finally {
            UserContext.clear();
        }
    }

    @Test
    @DisplayName("查看他人资料时隐藏邮箱、手机号、学号（隐私保护）")
    void otherUserProfileMasksSensitiveFields() {
        User u = bcryptUser("student1", "123456", 1);
        u.setId(2L);
        u.setEmail("student1@example.com");
        u.setPhone("13800000000");
        u.setStudentNo("S001");
        when(userMapper.selectById(2L)).thenReturn(u);
        UserContext.set(3L, "other", "STUDENT");
        try {
            UserVO vo = userService.getUserById(2L);
            assertNull(vo.getEmail());
            assertNull(vo.getPhone());
            assertNull(vo.getStudentNo());
        } finally {
            UserContext.clear();
        }
    }
}