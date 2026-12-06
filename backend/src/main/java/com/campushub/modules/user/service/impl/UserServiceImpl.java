package com.campushub.modules.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campushub.common.exception.BusinessException;
import com.campushub.common.result.ResultCode;
import com.campushub.common.security.LoginAttemptService;
import com.campushub.common.utils.JwtUtils;
import com.campushub.modules.user.dto.LoginDTO;
import com.campushub.modules.user.dto.RegisterDTO;
import com.campushub.modules.user.entity.User;
import com.campushub.modules.user.mapper.UserMapper;
import com.campushub.modules.user.service.UserService;
import com.campushub.modules.user.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserMapper userMapper;
    private final JwtUtils jwtUtils;
    private final LoginAttemptService loginAttemptService;

    @Override
    public UserVO login(LoginDTO dto) {
        String username = dto.getUsername();

        // 0. 先判锁定：已达失败上限就直接拒绝，不再查库
        //    这样暴力破解时连数据库都打不到，顺带挡住"大量无效查询"这一层压力
        if (loginAttemptService.isLocked(username)) {
            long minutes = Math.max(1, loginAttemptService.remainLockMinutes(username));
            throw new BusinessException(ResultCode.LOGIN_LOCKED.getCode(),
                    "登录失败次数过多，账号已锁定，请 " + minutes + " 分钟后再试");
        }

        // 1. 查询用户
        User user = userMapper.selectOne(
            new LambdaQueryWrapper<User>().eq(User::getUsername, username)
        );
        if (user == null) {
            // 不直接说"用户不存在"：那等于告诉攻击者这个账号可以注册/爆破
            onLoginFailure(username);
        }
        
        // 2. 校验密码（MD5）
        String md5Password = DigestUtils.md5DigestAsHex(dto.getPassword().getBytes());
        if (!md5Password.equals(user.getPassword())) {
            onLoginFailure(username);
        }
        
        // 3. 检查状态
        if (user.getStatus() == 0) {
            throw new BusinessException(ResultCode.USER_DISABLED);
        }
        
        // 4. 登录成功，清空失败计数，避免历史失败次数影响下次登录
        loginAttemptService.clear(username);

        // 5. 生成Token
        String token = jwtUtils.generateToken(user.getId(), user.getUsername(), user.getRole());
        
        // 6. 返回VO
        return convertToVO(user, token);
    }

    /**
     * 统一处理登录失败：累计次数并抛出带剩余次数的提示
     * <p>
     * 抽成私有方法是为了让"用户不存在"和"密码错误"走同一条路径——
     * 两者的返回文案、计数规则完全一致，攻击者无法通过响应差异判断账号是否存在。
     * 方法内部必然抛异常，所以调用处不需要 return。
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
            new LambdaQueryWrapper<User>().eq(User::getUsername, dto.getUsername())
        );
        if (count > 0) {
            throw new BusinessException("用户名已存在");
        }
        
        // 2. 创建用户
        User user = new User();
        user.setUsername(dto.getUsername());
        user.setPassword(DigestUtils.md5DigestAsHex(dto.getPassword().getBytes()));
        user.setNickname(dto.getNickname());
        user.setEmail(dto.getEmail());
        user.setPhone(dto.getPhone());
        user.setRole("STUDENT");
        user.setStatus(1);
        
        userMapper.insert(user);
        
        // 3. 生成Token
        String token = jwtUtils.generateToken(user.getId(), user.getUsername(), user.getRole());
        
        return convertToVO(user, token);
    }

    @Override
    public UserVO getCurrentUser() {
        Long userId = com.campushub.common.utils.UserContext.getUserId();
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        return convertToVO(user, null);
    }

    @Override
    public User getUserById(Long id) {
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        return user;
    }

    @Override
    public UserVO updateProfile(User user) {
        Long userId = com.campushub.common.utils.UserContext.getUserId();
        User exist = userMapper.selectById(userId);
        if (exist == null) {
            throw new BusinessException("用户不存在");
        }
        user.setId(userId);
        user.setPassword(null);          // 不允许通过此接口改密码
        user.setUsername(null);          // 用户名不可改
        user.setRole(null);
        user.setStatus(null);
        userMapper.updateById(user);
        return convertToVO(userMapper.selectById(userId), null);
    }

    @Override
    public Page<User> pageUsers(int page, int size, String keyword) {
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<User> qw =
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<>();
        if (org.springframework.util.StringUtils.hasText(keyword)) {
            qw.like(User::getUsername, keyword).or().like(User::getNickname, keyword);
        }
        qw.orderByDesc(User::getCreateTime);
        return userMapper.selectPage(new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(page, size), qw);
    }

    @Override
    public void changeStatus(Long userId, Integer status) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        user.setStatus(status);
        userMapper.updateById(user);
    }

    @Override
    public void changeRole(Long userId, String role) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        user.setRole(role);
        userMapper.updateById(user);
    }

    private UserVO convertToVO(User user, String token) {
        UserVO vo = new UserVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setAvatar(user.getAvatar());
        vo.setRole(user.getRole());
        vo.setToken(token);
        return vo;
    }
}
