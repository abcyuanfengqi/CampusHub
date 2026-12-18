package com.campushub.modules.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campushub.common.exception.BusinessException;
import com.campushub.common.result.ResultCode;
import com.campushub.common.security.LoginAttemptService;
import com.campushub.common.security.TokenStateService;
import com.campushub.common.utils.JwtUtils;
import com.campushub.common.utils.UserContext;
import com.campushub.modules.user.dto.LoginDTO;
import com.campushub.modules.user.dto.RegisterDTO;
import com.campushub.modules.user.entity.User;
import com.campushub.modules.user.mapper.UserMapper;
import com.campushub.modules.user.service.UserService;
import com.campushub.modules.user.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;
import org.springframework.util.StringUtils;

import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^$|^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^$|^1[3-9]\\d{9}$");

    private final UserMapper userMapper;
    private final JwtUtils jwtUtils;
    private final LoginAttemptService loginAttemptService;
    private final PasswordEncoder passwordEncoder;
    private final TokenStateService tokenStateService;

    @Override
    public UserVO login(LoginDTO dto) {
        String username = dto.getUsername();

        // 0. 先判锁定：已达失败上限就直接拒绝，不再查库
        if (loginAttemptService.isLocked(username)) {
            long minutes = Math.max(1, loginAttemptService.remainLockMinutes(username));
            throw new BusinessException(ResultCode.LOGIN_LOCKED.getCode(),
                    "登录失败次数过多，账号已锁定，请 " + minutes + " 分钟后再试");
        }

        // 1. 查询用户
        User user = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getUsername, username));
        if (user == null) {
            // 不直接说"用户不存在"：避免攻击者通过响应差异探测账号是否存在
            onLoginFailure(username);
        }

        // 2. 校验密码：BCrypt 为准；历史 MD5 账号验证通过后自动升级为 BCrypt
        String stored = user.getPassword() == null ? "" : user.getPassword();
        boolean matched;
        if (stored.startsWith("$2a$") || stored.startsWith("$2b$") || stored.startsWith("$2y$")) {
            matched = passwordEncoder.matches(dto.getPassword(), stored);
        } else {
            String md5 = DigestUtils.md5DigestAsHex(dto.getPassword().getBytes());
            matched = md5.equalsIgnoreCase(stored);
            if (matched) {
                // 无盐 MD5 一旦验证通过就原地升级为带盐 BCrypt，存量账号平滑迁移
                user.setPassword(passwordEncoder.encode(dto.getPassword()));
                userMapper.updateById(user);
            }
        }
        if (!matched) {
            onLoginFailure(username);
        }

        // 3. 检查状态
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw new BusinessException(ResultCode.USER_DISABLED);
        }

        // 4. 登录成功，清空失败计数
        loginAttemptService.clear(username);

        // 5. 生成 Token
        String token = jwtUtils.generateToken(user.getId(), user.getUsername(), user.getRole());

        // 6. 返回 VO
        return convertToVO(user, token);
    }

    /**
     * 统一处理登录失败：累计次数并抛出带剩余次数的提示
     * 用户不存在与密码错误走同一条路径，避免账号枚举。
     */
    private void onLoginFailure(String username) {
        int times = loginAttemptService.recordFailure(username);
        int remain = LoginAttemptService.MAX_FAIL_TIMES - times;
        if (remain <= 0) {
            throw new BusinessException(ResultCode.LOGIN_LOCKED.getCode(), "登录失败次数过多，账号已锁定 15 分钟");
        }
        throw new BusinessException(ResultCode.USER_PASSWORD_ERROR.getCode(),
                "用户名或密码错误，还可尝试 " + remain + " 次");
    }

    @Override
    public UserVO register(RegisterDTO dto) {
        // 1. 检查用户名是否已存在
        Long count = userMapper.selectCount(
                new LambdaQueryWrapper<User>().eq(User::getUsername, dto.getUsername()));
        if (count > 0) {
            throw new BusinessException("用户名已存在");
        }

        // 2. 创建用户（BCrypt 加盐哈希）
        User user = new User();
        user.setUsername(dto.getUsername());
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        // 昵称未填时默认使用用户名，避免前端展示空昵称
        user.setNickname(StringUtils.hasText(dto.getNickname()) ? dto.getNickname().trim() : dto.getUsername());
        user.setEmail(dto.getEmail());
        user.setPhone(dto.getPhone());
        user.setRole("STUDENT");
        user.setStatus(1);

        userMapper.insert(user);

        // 3. 生成 Token
        String token = jwtUtils.generateToken(user.getId(), user.getUsername(), user.getRole());

        return convertToVO(user, token);
    }

    @Override
    public UserVO getCurrentUser() {
        Long userId = UserContext.getUserId();
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        return convertToVO(user, null);
    }

    @Override
    public UserVO getUserById(Long id) {
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        UserVO vo = convertToVO(user, null);
        // 隐私保护：非本人且非管理员查看时，隐藏邮箱、手机号、学号等敏感字段
        boolean self = id.equals(UserContext.getUserIdOrNull());
        if (!self && !UserContext.isAdmin()) {
            vo.setEmail(null);
            vo.setPhone(null);
            vo.setStudentNo(null);
        }
        return vo;
    }

    @Override
    public UserVO updateProfile(User user) {
        Long userId = UserContext.getUserId();
        User exist = userMapper.selectById(userId);
        if (exist == null) {
            throw new BusinessException("用户不存在");
        }
        // 字段合法性校验（与注册时的规则保持一致）
        if (user.getNickname() != null && user.getNickname().trim().length() > 20) {
            throw new BusinessException("昵称最长 20 个字符");
        }
        if (user.getEmail() != null && !EMAIL_PATTERN.matcher(user.getEmail().trim()).matches()) {
            throw new BusinessException("邮箱格式不正确");
        }
        if (user.getPhone() != null && !PHONE_PATTERN.matcher(user.getPhone().trim()).matches()) {
            throw new BusinessException("手机号格式不正确");
        }
        if (user.getDepartment() != null && user.getDepartment().trim().length() > 30) {
            throw new BusinessException("院系名称最长 30 个字符");
        }
        if (user.getStudentNo() != null && user.getStudentNo().trim().length() > 20) {
            throw new BusinessException("学号最长 20 个字符");
        }
        if (user.getSkills() != null && user.getSkills().trim().length() > 100) {
            throw new BusinessException("技能标签最长 100 个字符");
        }
        user.setId(userId);
        user.setPassword(null);          // 不允许通过此接口改密码
        user.setUsername(null);          // 用户名不可改
        user.setRole(null);
        user.setStatus(null);
        user.setCreateTime(null);
        userMapper.updateById(user);
        return convertToVO(userMapper.selectById(userId), null);
    }

    @Override
    public Page<UserVO> pageUsers(int page, int size, String keyword) {
        LambdaQueryWrapper<User> qw = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            qw.like(User::getUsername, keyword).or().like(User::getNickname, keyword);
        }
        qw.orderByDesc(User::getCreateTime);
        Page<User> result = userMapper.selectPage(new Page<>(page, size), qw);
        Page<UserVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(result.getRecords().stream().map(u -> convertToVO(u, null)).toList());
        return voPage;
    }

    @Override
    public void changeStatus(Long userId, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException("状态值不合法（0=禁用，1=启用）");
        }
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        if (userId.equals(UserContext.getUserId()) && status == 0) {
            throw new BusinessException("不能禁用当前登录的管理员账号");
        }
        user.setStatus(status);
        userMapper.updateById(user);
        // 禁用后旧 Token 立即失效；重新启用时清除禁用标记
        if (status == 0) {
            tokenStateService.disable(userId);
        } else {
            tokenStateService.enable(userId);
        }
    }

    @Override
    public void changeRole(Long userId, String role) {
        if (!"ADMIN".equals(role) && !"STUDENT".equals(role) && !"CLUB_LEADER".equals(role)) {
            throw new BusinessException("角色不合法");
        }
        if (userId.equals(UserContext.getUserId())) {
            throw new BusinessException("不能修改自己的角色，请让其他管理员操作");
        }
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        user.setRole(role);
        userMapper.updateById(user);
        // 角色即时生效：拦截器优先读取此覆盖值，无需用户重新登录
        tokenStateService.overrideRole(userId, role);
    }

    @Override
    public void changePassword(String oldPassword, String newPassword) {
        if (!StringUtils.hasText(oldPassword) || !StringUtils.hasText(newPassword)) {
            throw new BusinessException("原密码和新密码不能为空");
        }
        if (newPassword.length() < 6 || newPassword.length() > 32) {
            throw new BusinessException("新密码长度需在 6~32 之间");
        }
        Long userId = UserContext.getUserId();
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        String stored = user.getPassword() == null ? "" : user.getPassword();
        boolean matched = stored.startsWith("$2")
                ? passwordEncoder.matches(oldPassword, stored)
                : DigestUtils.md5DigestAsHex(oldPassword.getBytes()).equalsIgnoreCase(stored);
        if (!matched) {
            throw new BusinessException("原密码不正确");
        }
        if (oldPassword.equals(newPassword)) {
            throw new BusinessException("新密码不能与原密码相同");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        userMapper.updateById(user);
        // 改密后 Token 版本号自增，此前签发的 Token 全部作废，前端需重新登录
        tokenStateService.bumpTokenVersion(userId);
    }

    @Override
    public void promoteToClubLeader(Long userId) {
        if (userId == null) {
            return;
        }
        User user = userMapper.selectById(userId);
        if (user == null || !"STUDENT".equals(user.getRole())) {
            return;
        }
        user.setRole("CLUB_LEADER");
        userMapper.updateById(user);
        tokenStateService.overrideRole(userId, "CLUB_LEADER");
    }

    @Override
    public void demoteFromClubLeader(Long userId) {
        if (userId == null) {
            return;
        }
        User user = userMapper.selectById(userId);
        if (user == null || !"CLUB_LEADER".equals(user.getRole())) {
            return;
        }
        user.setRole("STUDENT");
        userMapper.updateById(user);
        tokenStateService.overrideRole(userId, "STUDENT");
    }

    private UserVO convertToVO(User user, String token) {
        UserVO vo = new UserVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setAvatar(user.getAvatar());
        vo.setRole(user.getRole());
        vo.setEmail(user.getEmail());
        vo.setPhone(user.getPhone());
        vo.setDepartment(user.getDepartment());
        vo.setStudentNo(user.getStudentNo());
        vo.setSkills(user.getSkills());
        vo.setStatus(user.getStatus());
        vo.setCreateTime(user.getCreateTime());
        vo.setToken(token);
        return vo;
    }
}