package com.campushub.modules.club.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campushub.common.annotation.AuditLog;
import com.campushub.common.annotation.RequireRole;
import com.campushub.common.result.Result;
import com.campushub.common.utils.UserContext;
import com.campushub.modules.club.entity.Club;
import com.campushub.modules.club.entity.ClubPost;
import com.campushub.modules.club.service.ClubService;
import com.campushub.modules.club.vo.ClubMemberVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 社团管理接口（M2）
 */
@RestController
@RequestMapping("/club")
@RequiredArgsConstructor
public class ClubController {

    private final ClubService clubService;

    /** 创建社团（状态 PENDING） */
    @PostMapping
    public Result<Club> create(@RequestBody Club club) {
        club.setLeaderId(UserContext.getUserId());
        return Result.success(clubService.createClub(club));
    }

    /** 管理员审批（状态机 PENDING→APPROVED/REJECTED） */
    @PutMapping("/{id}/approve")
    @RequireRole("ADMIN")
    @AuditLog(module = "社团管理", action = "审批社团")
    public Result<Club> approve(@PathVariable Long id, @RequestParam boolean pass,
                                @RequestParam(required = false) String reason) {
        return Result.success(clubService.approve(id, pass, reason));
    }

    /** 解散社团（社长或管理员，状态机→DISBANDED） */
    @PutMapping("/{id}/disband")
    @AuditLog(module = "社团管理", action = "解散社团")
    public Result<Club> disband(@PathVariable Long id) {
        return Result.success(clubService.disband(id));
    }

    /** 更新社团资料（仅社长） */
    @PutMapping
    public Result<Club> update(@RequestBody Club club) {
        return Result.success(clubService.updateClub(club));
    }

    /** 分页查询社团 */
    @GetMapping
    public Result<Page<Club>> page(@RequestParam(defaultValue = "1") int page,
                                   @RequestParam(defaultValue = "10") int size,
                                   @RequestParam(required = false) String keyword,
                                   @RequestParam(required = false) String category,
                                   @RequestParam(required = false) String status,
                                   @RequestParam(required = false) String sortBy) {
        return Result.success(clubService.pageClubs(page, size, keyword, category, status, sortBy));
    }

    /** 我加入的社团（注意：必须放在 /{id} 之前，避免 mine 被当成路径变量） */
    @GetMapping("/mine")
    public Result<List<Club>> mine() {
        return Result.success(clubService.myClubs(UserContext.getUserId()));
    }

    /** 社团详情 */
    @GetMapping("/{id}")
    public Result<Club> detail(@PathVariable Long id) {
        return Result.success(clubService.getClub(id));
    }

    /** 成员列表（含用户名/昵称/头像/申请理由） */
    @GetMapping("/{id}/members")
    public Result<List<ClubMemberVO>> members(@PathVariable Long id) {
        return Result.success(clubService.members(id));
    }

    /** 申请加入社团（提交申请理由，进入待审批） */
    @PostMapping("/{id}/join")
    public Result<Void> join(@PathVariable Long id, @RequestParam(required = false) String reason) {
        clubService.applyJoin(id, reason);
        return Result.success();
    }

    /** 审批成员（社长/管理员） */
    @PutMapping("/{id}/members/{memberId}")
    @AuditLog(module = "社团管理", action = "审批入社申请")
    public Result<Void> approveMember(@PathVariable Long id, @PathVariable Long memberId,
                                      @RequestParam boolean pass) {
        clubService.approveMember(id, memberId, pass);
        return Result.success();
    }

    /** 移除成员（社长/管理员） */
    @DeleteMapping("/{id}/members/{memberId}")
    @AuditLog(module = "社团管理", action = "移除社团成员")
    public Result<Void> removeMember(@PathVariable Long id, @PathVariable Long memberId) {
        clubService.removeMember(id, memberId);
        return Result.success();
    }

    /** 分配/转让成员角色（社长/管理员）：role=LEADER 表示转让社长，role=MEMBER 表示设为普通成员 */
    @PutMapping("/{id}/members/{memberId}/role")
    @AuditLog(module = "社团管理", action = "分配成员角色")
    public Result<Void> changeRole(@PathVariable Long id, @PathVariable Long memberId,
                                   @RequestParam String role) {
        clubService.changeMemberRole(id, memberId, role);
        return Result.success();
    }

    /** 退出社团 */
    @DeleteMapping("/{id}/leave")
    public Result<Void> leave(@PathVariable Long id) {
        clubService.leave(id);
        return Result.success();
    }

    /** 发布社团动态（仅成员/社长/管理员） */
    @PostMapping("/{id}/post")
    public Result<ClubPost> publishPost(@PathVariable Long id, @RequestBody ClubPost post) {
        post.setClubId(id);
        post.setUserId(UserContext.getUserId());
        return Result.success(clubService.publishPost(post));
    }

    /** 社团动态列表 */
    @GetMapping("/{id}/posts")
    public Result<List<ClubPost>> posts(@PathVariable Long id) {
        return Result.success(clubService.posts(id));
    }

    /** 我的申请记录 */
    @GetMapping("/joins/mine")
    public Result<List<Map<String, Object>>> myJoins() {
        return Result.success(clubService.myJoins(UserContext.getUserId()));
    }
}