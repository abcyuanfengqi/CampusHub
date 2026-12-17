package com.campushub.modules.club.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 社团成员视图对象（关联用户昵称/头像，供成员表与审批台展示）
 */
@Data
public class ClubMemberVO {
    private Long id;
    private Long clubId;
    private Long userId;
    private String username;
    private String nickname;
    private String avatar;
    private String role;
    private String status;
    private String applyReason;
    private LocalDateTime joinTime;
}