package com.campushub.modules.user.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campushub.modules.user.dto.LoginDTO;
import com.campushub.modules.user.dto.RegisterDTO;
import com.campushub.modules.user.entity.User;
import com.campushub.modules.user.vo.UserVO;

public interface UserService {
    UserVO login(LoginDTO dto);
    UserVO register(RegisterDTO dto);
    UserVO getCurrentUser();
    UserVO getUserById(Long id);
    UserVO updateProfile(User user);
    Page<UserVO> pageUsers(int page, int size, String keyword);
    void changeStatus(Long userId, Integer status);
    void changeRole(Long userId, String role);
    void changePassword(String oldPassword, String newPassword);
    /** 社团审批通过后：若创建人仍是普通学生，则自动升级为社长角色（CLUB_LEADER） */
    void promoteToClubLeader(Long userId);
    /** 社长转让/社团解散后：若其不再负责任何正常社团，则降回普通学生（STUDENT） */
    void demoteFromClubLeader(Long userId);
}