package com.campushub.modules.user.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户视图对象：对外只暴露安全字段（不含 password）
 */
@Data
public class UserVO {
    private Long id;
    private String username;
    private String nickname;
    private String avatar;
    private String role;
    private String email;
    private String phone;
    private String department;
    private String studentNo;
    private String skills;
    private Integer status;
    private LocalDateTime createTime;
    private String token;
}