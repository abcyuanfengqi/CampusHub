package com.campushub.modules.competition.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campushub.modules.competition.entity.Competition;
import com.campushub.modules.competition.entity.CompetitionTeam;
import com.campushub.modules.competition.vo.TeamMemberVO;

import java.util.List;
import java.util.Map;

public interface CompetitionService {
    Competition createCompetition(Competition c);
    Page<Competition> pageCompetitions(int page, int size, String keyword, String level);
    Competition getCompetition(Long id);
    CompetitionTeam createTeam(Long competitionId, String name, String description, int maxMembers);
    List<CompetitionTeam> teams(Long competitionId);
    void applyTeam(Long teamId);                 // 申请加入队伍（PENDING，待队长审批）
    void approveTeamMember(Long teamId, Long memberId, boolean pass); // 队长审批入队申请
    Competition updateProgress(Long id, String progress); // 更新竞赛进度
    void leaveTeam(Long teamId);
    void disbandTeam(Long teamId);
    void kickMember(Long teamId, Long memberId);
    List<TeamMemberVO> teamMembers(Long teamId);
    List<Map<String, Object>> myTeams(Long userId);
    void updateStatus();  // 定时更新竞赛状态（按日期）
}