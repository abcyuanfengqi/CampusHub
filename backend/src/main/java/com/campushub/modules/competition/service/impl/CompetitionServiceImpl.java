package com.campushub.modules.competition.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campushub.common.event.EventPublisher;
import com.campushub.common.exception.BusinessException;
import com.campushub.common.utils.UserContext;
import com.campushub.modules.competition.entity.Competition;
import com.campushub.modules.competition.entity.CompetitionTeam;
import com.campushub.modules.competition.entity.TeamMember;
import com.campushub.modules.competition.mapper.CompetitionMapper;
import com.campushub.modules.competition.mapper.CompetitionTeamMapper;
import com.campushub.modules.competition.mapper.TeamMemberMapper;
import com.campushub.modules.competition.service.CompetitionService;
import com.campushub.modules.competition.vo.TeamMemberVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 竞赛组队服务（M3）
 * 状态机: RECRUITING → IN_PROGRESS → FINISHED
 * 满员控制：条件更新（member_count < max_members）保证并发下不超员
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CompetitionServiceImpl implements CompetitionService {

    private final CompetitionMapper competitionMapper;
    private final CompetitionTeamMapper teamMapper;
    private final TeamMemberMapper memberMapper;
    private final EventPublisher eventPublisher;

    @Override
    public Competition createCompetition(Competition c) {
        if (!StringUtils.hasText(c.getName())) {
            throw new BusinessException("竞赛名称不能为空");
        }
        if (c.getName().trim().length() > 60) {
            throw new BusinessException("竞赛名称不能超过 60 个字符");
        }
        if (StringUtils.hasText(c.getLevel()) && !List.of("SCHOOL", "PROVINCE", "NATIONAL").contains(c.getLevel())) {
            throw new BusinessException("竞赛级别不合法（仅支持 SCHOOL / PROVINCE / NATIONAL）");
        }
        if (c.getStartDate() != null && c.getEndDate() != null && c.getEndDate().isBefore(c.getStartDate())) {
            throw new BusinessException("竞赛结束日期不能早于开始日期");
        }
        if (c.getRegisterDeadline() != null && c.getStartDate() != null
                && c.getRegisterDeadline().isAfter(c.getStartDate())) {
            throw new BusinessException("报名截止日期不能晚于竞赛开始日期");
        }
        c.setId(null);                  // 防止前端传入 id 覆盖已有记录
        c.setName(c.getName().trim());
        c.setStatus("RECRUITING");
        c.setCreateTime(LocalDateTime.now());
        competitionMapper.insert(c);
        return c;
    }

    @Override
    public Page<Competition> pageCompetitions(int page, int size, String keyword, String level) {
        LambdaQueryWrapper<Competition> qw = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            qw.like(Competition::getName, keyword);
        }
        if (StringUtils.hasText(level)) {
            qw.eq(Competition::getLevel, level);
        }
        qw.orderByDesc(Competition::getCreateTime);
        return competitionMapper.selectPage(new Page<>(page, size), qw);
    }

    @Override
    public Competition getCompetition(Long id) {
        Competition c = competitionMapper.selectById(id);
        if (c == null) {
            throw new BusinessException("竞赛不存在");
        }
        return c;
    }

    /** 报名截止校验：超过 registerDeadline 不允许建队/入队 */
    private void checkDeadline(Competition c) {
        if (c.getRegisterDeadline() != null && LocalDate.now().isAfter(c.getRegisterDeadline())) {
            throw new BusinessException("报名已于 " + c.getRegisterDeadline() + " 截止，不能建队或入队");
        }
    }

    @Override
    @Transactional
    public CompetitionTeam createTeam(Long competitionId, String name, String description, int maxMembers) {
        Competition c = getCompetition(competitionId);
        if (!"RECRUITING".equals(c.getStatus())) {
            throw new BusinessException("竞赛当前不在报名阶段");
        }
        checkDeadline(c);
        if (!StringUtils.hasText(name)) {
            throw new BusinessException("队伍名称不能为空");
        }
        Long userId = UserContext.getUserId();
        // 一人一赛只能在一支队伍：已加入其他队伍时不能重复建队
        if (teamMapper.countUserTeamsInCompetition(competitionId, userId) > 0) {
            throw new BusinessException("您已参加该竞赛的队伍，不能重复创建或加入");
        }
        Long count = teamMapper.selectCount(
                new LambdaQueryWrapper<CompetitionTeam>()
                        .eq(CompetitionTeam::getCompetitionId, competitionId)
                        .eq(CompetitionTeam::getLeaderId, userId));
        if (count > 0) {
            throw new BusinessException("您已在该竞赛创建过队伍");
        }
        CompetitionTeam team = new CompetitionTeam();
        team.setCompetitionId(competitionId);
        team.setName(name.trim());
        team.setLeaderId(userId);
        team.setDescription(description);
        team.setMemberCount(1);
        // 队伍规模限制在 2~20 人，避免异常值
        int size = maxMembers > 0 ? Math.min(Math.max(maxMembers, 2), 20) : 5;
        team.setMaxMembers(size);
        team.setStatus("RECRUITING");
        team.setCreateTime(LocalDateTime.now());
        teamMapper.insert(team);

        TeamMember leader = new TeamMember();
        leader.setTeamId(team.getId());
        leader.setUserId(userId);
        leader.setRole("LEADER");
        leader.setStatus("APPROVED");
        leader.setJoinTime(LocalDateTime.now());
        memberMapper.insert(leader);
        return team;
    }

    @Override
    public List<CompetitionTeam> teams(Long competitionId) {
        return teamMapper.selectList(
                new LambdaQueryWrapper<CompetitionTeam>()
                        .eq(CompetitionTeam::getCompetitionId, competitionId)
                        .orderByDesc(CompetitionTeam::getCreateTime));
    }

    @Override
    @Transactional
    public void applyTeam(Long teamId) {
        CompetitionTeam team = teamMapper.selectById(teamId);
        if (team == null) {
            throw new BusinessException("队伍不存在");
        }
        Competition c = getCompetition(team.getCompetitionId());
        if (!"RECRUITING".equals(c.getStatus())) {
            throw new BusinessException("竞赛当前不在报名阶段");
        }
        checkDeadline(c);
        Long userId = UserContext.getUserId();
        if (team.getLeaderId().equals(userId)) {
            throw new BusinessException("您是队长，无需申请加入");
        }
        TeamMember exist = memberMapper.selectOne(
                new LambdaQueryWrapper<TeamMember>()
                        .eq(TeamMember::getTeamId, teamId)
                        .eq(TeamMember::getUserId, userId));
        if (exist != null) {
            if ("PENDING".equals(exist.getStatus())) {
                throw new BusinessException("您已提交入队申请，请等待队长审批");
            }
            if (exist.getStatus() == null || "APPROVED".equals(exist.getStatus())) {
                throw new BusinessException("已在该队伍中");
            }
            // REJECTED：允许重新申请（复用原记录，唯一键 uk_team_user）
            if (team.getMemberCount() >= team.getMaxMembers()) {
                throw new BusinessException("队伍已满员");
            }
            if (teamMapper.countUserTeamsInCompetition(team.getCompetitionId(), userId) > 0) {
                throw new BusinessException("您已参加该竞赛的其他队伍，不能重复申请");
            }
            exist.setStatus("PENDING");
            exist.setJoinTime(LocalDateTime.now());
            memberMapper.updateById(exist);
            // 重新申请同样通知队长审批（原实现提前 return，队长收不到通知）
            publishTeamJoinPending(team, userId);
            return;
        }
        if (team.getMemberCount() >= team.getMaxMembers()) {
            throw new BusinessException("队伍已满员");
        }
        // 一人一赛只能加入一支队伍：已在本竞赛其他队伍中则拒绝
        if (teamMapper.countUserTeamsInCompetition(team.getCompetitionId(), userId) > 0) {
            throw new BusinessException("您已参加该竞赛的其他队伍，不能重复申请");
        }
        TeamMember member = new TeamMember();
        member.setTeamId(teamId);
        member.setUserId(userId);
        member.setRole("MEMBER");
        member.setStatus("PENDING");
        member.setJoinTime(LocalDateTime.now());
        memberMapper.insert(member);
        publishTeamJoinPending(team, userId);
    }

    /** 通知队长有新成员申请（复用 TEAM_JOIN_EVENT，消息文案为“新成员申请”） */
    private void publishTeamJoinPending(CompetitionTeam team, Long applicantId) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("teamId", team.getId());
        payload.put("competitionId", team.getCompetitionId());
        payload.put("teamName", team.getName());
        payload.put("leaderId", team.getLeaderId());
        payload.put("userId", applicantId);
        payload.put("memberName", UserContext.getUsername());
        payload.put("result", "PENDING");
        eventPublisher.publish("TEAM_JOIN_EVENT", team.getLeaderId(), payload);
    }

    @Override
    @Transactional
    public void approveTeamMember(Long teamId, Long memberId, boolean pass) {
        CompetitionTeam team = teamMapper.selectById(teamId);
        if (team == null) {
            throw new BusinessException("队伍不存在");
        }
        if (!UserContext.isAdmin() && !team.getLeaderId().equals(UserContext.getUserId())) {
            throw new BusinessException("仅队长或管理员可审批入队申请");
        }
        TeamMember member = memberMapper.selectById(memberId);
        if (member == null || !member.getTeamId().equals(teamId)) {
            throw new BusinessException("申请记录不存在");
        }
        if (!"PENDING".equals(member.getStatus())) {
            throw new BusinessException("该申请已处理");
        }
        if (!pass) {
            member.setStatus("REJECTED");
            memberMapper.updateById(member);
            // 驳回也要通知申请人（原实现直接 return，申请人永远收不到结果）
            Map<String, Object> rejectPayload = new HashMap<>();
            rejectPayload.put("teamId", teamId);
            rejectPayload.put("competitionId", team.getCompetitionId());
            rejectPayload.put("teamName", team.getName());
            rejectPayload.put("leaderId", team.getLeaderId());
            rejectPayload.put("memberId", memberId);
            rejectPayload.put("userId", member.getUserId());
            rejectPayload.put("memberName", UserContext.getUsername());
            rejectPayload.put("result", "REJECTED");
            eventPublisher.publish("TEAM_JOIN_EVENT", team.getLeaderId(), rejectPayload);
            return;
        }
        Competition c = getCompetition(team.getCompetitionId());
        if (!"RECRUITING".equals(c.getStatus())) {
            throw new BusinessException("竞赛当前不在报名阶段，无法通过入队申请");
        }
        checkDeadline(c);
        // 条件更新：member_count < max_members 才 +1，并发下不超员
        int updated = teamMapper.update(null,
                new UpdateWrapper<CompetitionTeam>()
                        .eq("id", teamId)
                        .apply("member_count < max_members")
                        .setSql("member_count = member_count + 1"));
        if (updated == 0) {
            throw new BusinessException("队伍已满员");
        }
        member.setStatus("APPROVED");
        member.setJoinTime(LocalDateTime.now());
        memberMapper.updateById(member);

        CompetitionTeam after = teamMapper.selectById(teamId);
        if (after != null && after.getMemberCount() >= after.getMaxMembers()) {
            teamMapper.update(null, new UpdateWrapper<CompetitionTeam>()
                    .eq("id", teamId).set("status", "FULL"));
        }
        Map<String, Object> payload = new HashMap<>();
        payload.put("teamId", teamId);
        payload.put("competitionId", team.getCompetitionId());
        payload.put("teamName", team.getName());
        payload.put("leaderId", team.getLeaderId());
        payload.put("memberId", memberId);
        payload.put("userId", member.getUserId());
        payload.put("memberName", UserContext.getUsername());
        payload.put("result", "APPROVED");
        eventPublisher.publish("TEAM_JOIN_EVENT", team.getLeaderId(), payload);
    }

    @Override
    public Competition updateProgress(Long id, String progress) {
        if (!UserContext.isAdmin() && !UserContext.isLeader()) {
            throw new BusinessException("仅管理员或社长可更新竞赛进度");
        }
        if (progress == null || progress.trim().isEmpty() || progress.trim().length() > 100) {
            throw new BusinessException("进度说明不能为空且不超过 100 个字符");
        }
        Competition c = getCompetition(id);
        c.setProgress(progress.trim());
        competitionMapper.updateById(c);
        return c;
    }

    @Override
    @Transactional
    public void leaveTeam(Long teamId) {
        Long userId = UserContext.getUserId();
        TeamMember member = memberMapper.selectOne(
                new LambdaQueryWrapper<TeamMember>()
                        .eq(TeamMember::getTeamId, teamId)
                        .eq(TeamMember::getUserId, userId));
        if (member == null) {
            throw new BusinessException("您不在此队伍中");
        }
        if ("LEADER".equals(member.getRole())) {
            throw new BusinessException("队长不可退出，可解散队伍");
        }
        CompetitionTeam checkTeam = teamMapper.selectById(teamId);
        if (checkTeam != null) {
            Competition comp = competitionMapper.selectById(checkTeam.getCompetitionId());
            if (comp != null && !"RECRUITING".equals(comp.getStatus())) {
                throw new BusinessException("竞赛已开始或结束，不能再退出队伍");
            }
        }
        memberMapper.deleteById(member.getId());
        boolean wasApproved = member.getStatus() == null || "APPROVED".equals(member.getStatus());
        CompetitionTeam team = teamMapper.selectById(teamId);
        if (team != null && wasApproved) {
            team.setMemberCount(Math.max(1, team.getMemberCount() - 1));
            if ("FULL".equals(team.getStatus())) {
                team.setStatus("RECRUITING");
            }
            teamMapper.updateById(team);
        }
    }

    @Override
    @Transactional
    public void disbandTeam(Long teamId) {
        CompetitionTeam team = teamMapper.selectById(teamId);
        if (team == null) {
            throw new BusinessException("队伍不存在");
        }
        if (!UserContext.isAdmin() && !team.getLeaderId().equals(UserContext.getUserId())) {
            throw new BusinessException("仅队长或管理员可解散队伍");
        }
        memberMapper.delete(new LambdaQueryWrapper<TeamMember>().eq(TeamMember::getTeamId, teamId));
        teamMapper.deleteById(teamId);
    }

    @Override
    @Transactional
    public void kickMember(Long teamId, Long memberId) {
        CompetitionTeam team = teamMapper.selectById(teamId);
        if (team == null) {
            throw new BusinessException("队伍不存在");
        }
        if (!UserContext.isAdmin() && !team.getLeaderId().equals(UserContext.getUserId())) {
            throw new BusinessException("仅队长可移出成员");
        }
        TeamMember member = memberMapper.selectById(memberId);
        if (member == null || !member.getTeamId().equals(teamId)) {
            throw new BusinessException("成员不存在");
        }
        if ("LEADER".equals(member.getRole())) {
            throw new BusinessException("队长不可被移出");
        }
        boolean wasApproved = member.getStatus() == null || "APPROVED".equals(member.getStatus());
        memberMapper.deleteById(memberId);
        if (wasApproved) {
            team.setMemberCount(Math.max(1, team.getMemberCount() - 1));
            if ("FULL".equals(team.getStatus())) {
                team.setStatus("RECRUITING");
            }
            teamMapper.updateById(team);
        }
    }

    @Override
    public List<TeamMemberVO> teamMembers(Long teamId) {
        CompetitionTeam team = teamMapper.selectById(teamId);
        if (team == null) {
            throw new BusinessException("队伍不存在");
        }
        List<TeamMemberVO> all = memberMapper.selectTeamMemberVO(teamId);
        // 权限过滤：队长/管理员可见全部（含待审批申请）；其他用户仅见正式成员及自己的申请记录
        Long uid = UserContext.getUserIdOrNull();
        if (UserContext.isAdmin() || (uid != null && uid.equals(team.getLeaderId()))) {
            return all;
        }
        return all.stream()
                .filter(m -> m.getStatus() == null || "APPROVED".equals(m.getStatus()) || Objects.equals(m.getUserId(), uid))
                .toList();
    }

    @Override
    public List<Map<String, Object>> myTeams(Long userId) {
        List<TeamMember> members = memberMapper.selectList(
                new LambdaQueryWrapper<TeamMember>().eq(TeamMember::getUserId, userId));
        return members.stream().map(m -> {
            CompetitionTeam team = teamMapper.selectById(m.getTeamId());
            Competition comp = (team != null && team.getCompetitionId() != null)
                    ? competitionMapper.selectById(team.getCompetitionId()) : null;
            Map<String, Object> map = new HashMap<>();
            map.put("teamId", m.getTeamId());
            map.put("teamName", team != null ? team.getName() : "已删除");
            map.put("competitionId", team != null ? team.getCompetitionId() : null);
            map.put("competitionName", comp != null ? comp.getName() : "已删除");
            map.put("role", m.getRole());
            // 历史数据 status 为空按 APPROVED 处理；前端据此区分“申请审批中/已入队”
            map.put("status", m.getStatus() == null ? "APPROVED" : m.getStatus());
            map.put("joinTime", m.getJoinTime());
            return map;
        }).toList();
    }

    @Override
    @Transactional
    public void updateStatus() {
        LocalDate today = LocalDate.now();
        // 批量、带条件的状态推进
        int started = competitionMapper.update(null,
                new UpdateWrapper<Competition>()
                        .eq("status", "RECRUITING")
                        .isNotNull("start_date")
                        .le("start_date", today)
                        .set("status", "IN_PROGRESS"));

        int finished = competitionMapper.update(null,
                new UpdateWrapper<Competition>()
                        .eq("status", "IN_PROGRESS")
                        .isNotNull("end_date")
                        .lt("end_date", today)
                        .set("status", "FINISHED"));

        if (started + finished > 0) {
            log.info("竞赛状态自动流转：开始 {} 条，结束 {} 条", started, finished);
        }
    }
}