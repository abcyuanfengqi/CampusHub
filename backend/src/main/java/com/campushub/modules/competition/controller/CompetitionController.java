package com.campushub.modules.competition.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campushub.common.annotation.AuditLog;
import com.campushub.common.annotation.RequireRole;
import com.campushub.common.result.Result;
import com.campushub.common.utils.UserContext;
import com.campushub.modules.competition.entity.Competition;
import com.campushub.modules.competition.entity.CompetitionTeam;
import com.campushub.modules.competition.service.CompetitionService;
import com.campushub.modules.competition.vo.TeamMemberVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 竞赛组队接口（M3）
 */
@RestController
@RequestMapping("/competition")
@RequiredArgsConstructor
public class CompetitionController {

    private final CompetitionService competitionService;

    /** 发布竞赛（仅管理员或社长） */
    @PostMapping
    @RequireRole({"ADMIN", "CLUB_LEADER"})
    @AuditLog(module = "竞赛组队", action = "发布竞赛")
    public Result<Competition> create(@RequestBody Competition c) {
        return Result.success(competitionService.createCompetition(c));
    }

    /** 分页查询竞赛 */
    @GetMapping
    public Result<Page<Competition>> page(@RequestParam(defaultValue = "1") int page,
                                          @RequestParam(defaultValue = "10") int size,
                                          @RequestParam(required = false) String keyword,
                                          @RequestParam(required = false) String level) {
        return Result.success(competitionService.pageCompetitions(page, size, keyword, level));
    }

    /** 我的队伍（放在 /{id} 之前） */
    @GetMapping("/mine")
    public Result<List<Map<String, Object>>> mine() {
        return Result.success(competitionService.myTeams(UserContext.getUserId()));
    }

    /** 队伍成员（放在 /{id} 之前） */
    @GetMapping("/team/{teamId}/members")
    public Result<List<TeamMemberVO>> members(@PathVariable Long teamId) {
        return Result.success(competitionService.teamMembers(teamId));
    }

    /** 竞赛详情 */
    @GetMapping("/{id}")
    public Result<Competition> detail(@PathVariable Long id) {
        return Result.success(competitionService.getCompetition(id));
    }

    /** 创建队伍 */
    @PostMapping("/{id}/team")
    public Result<CompetitionTeam> createTeam(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        String name = (String) body.getOrDefault("name", "");
        String desc = (String) body.getOrDefault("description", "");
        int max = body.get("maxMembers") == null ? 5 : Integer.parseInt(body.get("maxMembers").toString());
        return Result.success(competitionService.createTeam(id, name, desc, max));
    }

    /** 队伍列表 */
    @GetMapping("/{id}/teams")
    public Result<List<CompetitionTeam>> teams(@PathVariable Long id) {
        return Result.success(competitionService.teams(id));
    }

    /** 申请加入队伍（提交申请 PENDING，等待队长审批；满员/重复/一人一赛校验） */
    @PostMapping("/team/{teamId}/join")
    public Result<Void> join(@PathVariable Long teamId) {
        competitionService.applyTeam(teamId);
        return Result.success();
    }

    /** 审批入队申请（队长或管理员；pass=true 通过 / false 驳回） */
    @PutMapping("/team/{teamId}/member/{memberId}/approve")
    public Result<Void> approveMember(@PathVariable Long teamId, @PathVariable Long memberId,
                                      @RequestParam boolean pass) {
        competitionService.approveTeamMember(teamId, memberId, pass);
        return Result.success();
    }

    /** 更新竞赛进度（管理员或社长） */
    @PutMapping("/{id}/progress")
    @RequireRole({"ADMIN", "CLUB_LEADER"})
    @AuditLog(module = "竞赛组队", action = "更新竞赛进度")
    public Result<Competition> updateProgress(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return Result.success(competitionService.updateProgress(id, body.get("progress")));
    }

    /** 退出队伍 */
    @DeleteMapping("/team/{teamId}/leave")
    public Result<Void> leave(@PathVariable Long teamId) {
        competitionService.leaveTeam(teamId);
        return Result.success();
    }

    /** 解散队伍（队长或管理员） */
    @DeleteMapping("/team/{teamId}")
    public Result<Void> disband(@PathVariable Long teamId) {
        competitionService.disbandTeam(teamId);
        return Result.success();
    }

    /** 移出成员（队长或管理员） */
    @DeleteMapping("/team/{teamId}/member/{memberId}")
    public Result<Void> kick(@PathVariable Long teamId, @PathVariable Long memberId) {
        competitionService.kickMember(teamId, memberId);
        return Result.success();
    }
}