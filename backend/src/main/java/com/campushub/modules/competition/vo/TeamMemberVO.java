package com.campushub.modules.competition.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 队伍成员视图对象（关联用户昵称/头像/技能标签）
 */
@Data
public class TeamMemberVO {
    private Long id;
    private Long teamId;
    private Long userId;
    private String username;
    private String nickname;
    private String avatar;
    private String skills;
    private String role;
    private String status;
    private LocalDateTime joinTime;
}