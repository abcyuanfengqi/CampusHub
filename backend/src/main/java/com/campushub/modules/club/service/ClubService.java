package com.campushub.modules.club.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campushub.modules.club.entity.Club;
import com.campushub.modules.club.entity.ClubPost;
import com.campushub.modules.club.vo.ClubMemberVO;

import java.util.List;
import java.util.Map;

public interface ClubService {
    Club createClub(Club club);                        // 创建社团（状态PENDING）
    Club approve(Long clubId, boolean pass, String reason); // 管理员审批（状态机）
    Club disband(Long clubId);                         // 解散（社长或管理员，状态机）
    Club updateClub(Club club);                        // 更新资料（仅社长）
    Page<Club> pageClubs(int page, int size, String keyword, String category, String status, String sortBy);
    Club getClub(Long id);
    List<Club> myClubs(Long userId);                   // 我加入的社团
    List<ClubMemberVO> members(Long clubId);           // 成员列表（含用户名/昵称/头像/申请理由）
    void applyJoin(Long clubId, String reason);        // 申请入社（状态 PENDING，待社长审批）
    void approveMember(Long clubId, Long memberId, boolean pass); // 审批成员（社长/管理员）
    void removeMember(Long clubId, Long memberId);     // 移除成员（社长/管理员）
    void changeMemberRole(Long clubId, Long memberId, String role); // 角色分配/社长转让（社长/管理员）
    void leave(Long clubId);                           // 退出社团
    ClubPost publishPost(ClubPost post);               // 发布动态（成员/社长/管理员）
    List<ClubPost> posts(Long clubId);                 // 社团动态
    List<Map<String, Object>> myJoins(Long userId);    // 我的申请记录
}