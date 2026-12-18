package com.campushub.modules.club.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campushub.common.event.EventPublisher;
import com.campushub.common.exception.BusinessException;
import com.campushub.common.utils.UserContext;
import com.campushub.modules.club.entity.Club;
import com.campushub.modules.club.entity.ClubMember;
import com.campushub.modules.club.entity.ClubPost;
import com.campushub.modules.club.mapper.ClubMapper;
import com.campushub.modules.club.mapper.ClubMemberMapper;
import com.campushub.modules.club.mapper.ClubPostMapper;
import com.campushub.modules.club.service.ClubService;
import com.campushub.modules.club.vo.ClubMemberVO;
import com.campushub.modules.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 社团模块服务（M2）
 * 状态机：PENDING → APPROVED / REJECTED → DISBANDED
 * 招新审批流：申请(PENDING) → 社长审批 → APPROVED / REJECTED
 * 成员数采用 SQL 原子增减（member_count = member_count ± 1），避免并发审批丢更新
 */
@Service
@RequiredArgsConstructor
public class ClubServiceImpl implements ClubService {

    private final ClubMapper clubMapper;
    private final ClubMemberMapper clubMemberMapper;
    private final ClubPostMapper clubPostMapper;
    private final EventPublisher eventPublisher;
    private final UserService userService;

    /** 当前操作者是否为该社团社长或管理员 */
    private boolean isLeaderOrAdmin(Club club) {
        return UserContext.isAdmin() || club.getLeaderId().equals(UserContext.getUserId());
    }

    /** 当前操作者是否为该社团已通过的成员（含社长） */
    private boolean isApprovedMember(Long clubId, Long userId) {
        Long count = clubMemberMapper.selectCount(new LambdaQueryWrapper<ClubMember>()
                .eq(ClubMember::getClubId, clubId)
                .eq(ClubMember::getUserId, userId)
                .eq(ClubMember::getStatus, "APPROVED"));
        return count != null && count > 0;
    }

    /** 若该用户不再是任何正常运营社团（APPROVED）的社长，则回收其 CLUB_LEADER 角色 */
    private void demoteIfNoApprovedClub(Long userId) {
        if (userId == null) {
            return;
        }
        Long count = clubMapper.selectCount(new LambdaQueryWrapper<Club>()
                .eq(Club::getLeaderId, userId)
                .eq(Club::getStatus, "APPROVED"));
        if (count == null || count == 0) {
            userService.demoteFromClubLeader(userId);
        }
    }

    @Override
    @Transactional
    public Club createClub(Club club) {
        if (!StringUtils.hasText(club.getName())) {
            throw new BusinessException("社团名称不能为空");
        }
        if (club.getName().trim().length() > 30) {
            throw new BusinessException("社团名称不能超过 30 个字符");
        }
        Long count = clubMapper.selectCount(
                new LambdaQueryWrapper<Club>().eq(Club::getName, club.getName()));
        if (count > 0) {
            throw new BusinessException("社团名称已存在");
        }
        club.setId(null);            // 防止前端传入 id 覆盖已有记录
        club.setName(club.getName().trim());
        club.setMemberCount(1);
        club.setStatus("PENDING");
        club.setCreateTime(LocalDateTime.now());
        club.setUpdateTime(LocalDateTime.now());
        clubMapper.insert(club);
        // 创建人自动成为社长成员
        ClubMember leader = new ClubMember();
        leader.setClubId(club.getId());
        leader.setUserId(club.getLeaderId());
        leader.setRole("LEADER");
        leader.setStatus("APPROVED");
        leader.setJoinTime(LocalDateTime.now());
        clubMemberMapper.insert(leader);
        return club;
    }

    @Override
    @Transactional
    public Club approve(Long clubId, boolean pass, String reason) {
        Club club = getClub(clubId);
        if (!"PENDING".equals(club.getStatus())) {
            throw new BusinessException("当前状态不允许审批（仅 PENDING 可审批）");
        }
        club.setStatus(pass ? "APPROVED" : "REJECTED");
        club.setUpdateTime(LocalDateTime.now());
        clubMapper.updateById(club);
        if (pass) {
            // 社团获批后，创建人若还是普通学生，自动升级为社长角色（可发布竞赛等）
            userService.promoteToClubLeader(club.getLeaderId());
        }
        // 异步通知社长审批结果
        Map<String, Object> payload = new HashMap<>();
        payload.put("clubId", clubId);
        payload.put("clubName", club.getName());
        payload.put("leaderId", club.getLeaderId());
        payload.put("result", pass ? "APPROVED" : "REJECTED");
        payload.put("reason", reason);
        eventPublisher.publish("CLUB_APPROVED_EVENT", club.getLeaderId(), payload);
        return club;
    }

    @Override
    @Transactional
    public Club disband(Long clubId) {
        Club club = getClub(clubId);
        // 仅社长本人或管理员可解散（修复任意登录用户可解散社团的越权漏洞）
        if (!isLeaderOrAdmin(club)) {
            throw new BusinessException("仅社长或管理员可解散社团");
        }
        if ("DISBANDED".equals(club.getStatus())) {
            throw new BusinessException("社团已解散");
        }
        club.setStatus("DISBANDED");
        club.setUpdateTime(LocalDateTime.now());
        clubMapper.updateById(club);
        // 解散后原社长若不再负责任何正常社团，回收 CLUB_LEADER 角色
        demoteIfNoApprovedClub(club.getLeaderId());
        return club;
    }

    @Override
    @Transactional
    public Club updateClub(Club club) {
        Club exist = getClub(club.getId());
        if (!isLeaderOrAdmin(exist)) {
            throw new BusinessException("仅社长可修改社团资料");
        }
        if ("DISBANDED".equals(exist.getStatus())) {
            throw new BusinessException("社团已解散");
        }
        // 不允许通过编辑接口篡改状态/成员数/社长/创建时间
        club.setStatus(null);
        club.setMemberCount(null);
        club.setLeaderId(null);
        club.setCreateTime(null);
        club.setUpdateTime(LocalDateTime.now());
        clubMapper.updateById(club);
        return getClub(club.getId());
    }

    @Override
    public Page<Club> pageClubs(int page, int size, String keyword, String category, String status, String sortBy) {
        LambdaQueryWrapper<Club> qw = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            qw.like(Club::getName, keyword);
        }
        if (StringUtils.hasText(category)) {
            qw.eq(Club::getCategory, category);
        }
        if (StringUtils.hasText(status)) {
            qw.eq(Club::getStatus, status);
        } else {
            qw.ne(Club::getStatus, "REJECTED").ne(Club::getStatus, "DISBANDED");
        }
        if ("hot".equalsIgnoreCase(sortBy) || "recommend".equalsIgnoreCase(sortBy)) {
            // 热度 / 推荐：按成员数降序，其次最近更新
            qw.orderByDesc(Club::getMemberCount).orderByDesc(Club::getUpdateTime);
        } else if ("name".equalsIgnoreCase(sortBy)) {
            qw.orderByAsc(Club::getName);
        } else {
            qw.orderByDesc(Club::getCreateTime);
        }
        return clubMapper.selectPage(new Page<>(page, size), qw);
    }

    @Override
    @Transactional
    public void changeMemberRole(Long clubId, Long memberId, String role) {
        Club club = getClub(clubId);
        if (!isLeaderOrAdmin(club)) {
            throw new BusinessException("仅社长或管理员可分配成员角色");
        }
        if (!"LEADER".equals(role) && !"MEMBER".equals(role)) {
            throw new BusinessException("角色只能是 LEADER 或 MEMBER");
        }
        ClubMember member = clubMemberMapper.selectById(memberId);
        if (member == null || !member.getClubId().equals(clubId)) {
            throw new BusinessException("成员记录不存在");
        }
        if (!"APPROVED".equals(member.getStatus())) {
            throw new BusinessException("仅已通过审批的成员可分配角色");
        }
        if ("LEADER".equals(role)) {
            if ("LEADER".equals(member.getRole())) {
                return; // 已经是社长
            }
            // 社长转让：原社长降为 MEMBER，目标成员升为 LEADER
            Long oldLeaderId = club.getLeaderId();
            clubMemberMapper.update(null, new UpdateWrapper<ClubMember>()
                    .eq("club_id", clubId)
                    .eq("user_id", club.getLeaderId())
                    .set("role", "MEMBER"));
            member.setRole("LEADER");
            clubMemberMapper.updateById(member);
            club.setLeaderId(member.getUserId());
            clubMapper.updateById(club);
            // 同步全局角色：新社长升级为 CLUB_LEADER；原社长若无其他正常社团则降回 STUDENT
            userService.promoteToClubLeader(member.getUserId());
            demoteIfNoApprovedClub(oldLeaderId);
        } else {
            if ("LEADER".equals(member.getRole())) {
                throw new BusinessException("不能直接降级社长，请先将社长转让给其他成员");
            }
            member.setRole("MEMBER");
            clubMemberMapper.updateById(member);
        }
    }

    @Override
    public Club getClub(Long id) {
        Club club = clubMapper.selectById(id);
        if (club == null) {
            throw new BusinessException("社团不存在");
        }
        return club;
    }

    @Override
    public List<Club> myClubs(Long userId) {
        List<ClubMember> members = clubMemberMapper.selectList(
                new LambdaQueryWrapper<ClubMember>()
                        .eq(ClubMember::getUserId, userId)
                        .eq(ClubMember::getStatus, "APPROVED"));
        if (members.isEmpty()) {
            return List.of();
        }
        List<Long> ids = members.stream().map(ClubMember::getClubId).toList();
        return clubMapper.selectBatchIds(ids);
    }

    @Override
    public List<ClubMemberVO> members(Long clubId) {
        // 社团不存在时直接报错，而不是返回空列表误导前端
        Club club = getClub(clubId);
        List<ClubMemberVO> all = clubMemberMapper.selectMemberVOByClubId(clubId);
        // 权限过滤：社长/管理员可见全部（含待审批申请与申请理由）；普通用户仅见已通过成员及自己的申请记录
        if (isLeaderOrAdmin(club)) {
            return all;
        }
        Long uid = UserContext.getUserIdOrNull();
        return all.stream()
                .filter(m -> "APPROVED".equals(m.getStatus()) || Objects.equals(m.getUserId(), uid))
                .toList();
    }

    @Override
    @Transactional
    public void applyJoin(Long clubId, String reason) {
        Club club = getClub(clubId);
        if (!"APPROVED".equals(club.getStatus())) {
            throw new BusinessException("社团未通过审批，暂不能加入");
        }
        Long userId = UserContext.getUserId();
        if (club.getLeaderId().equals(userId)) {
            throw new BusinessException("您已是该社团社长");
        }
        ClubMember exist = clubMemberMapper.selectOne(
                new LambdaQueryWrapper<ClubMember>()
                        .eq(ClubMember::getClubId, clubId)
                        .eq(ClubMember::getUserId, userId));
        if (exist != null) {
            if ("REJECTED".equals(exist.getStatus())) {
                // 被驳回后允许再次申请：复用同一条记录（唯一键限制不能重复插入）
                exist.setStatus("PENDING");
                exist.setApplyReason(reason);
                exist.setJoinTime(LocalDateTime.now());
                clubMemberMapper.updateById(exist);
                publishJoinPending(club, userId);
                return;
            }
            throw new BusinessException("PENDING".equals(exist.getStatus()) ? "入社申请已提交，等待社长审批" : "您已加入该社团");
        }
        // 招新审批流第一步：只创建 PENDING 申请，不直接入社、不增加成员数
        ClubMember member = new ClubMember();
        member.setClubId(clubId);
        member.setUserId(userId);
        member.setRole("MEMBER");
        member.setStatus("PENDING");
        member.setApplyReason(reason);
        member.setJoinTime(LocalDateTime.now());
        clubMemberMapper.insert(member);
        // 体验升级：有新入社申请时异步通知社长及时审批（原实现只通知申请人审批结果）
        publishJoinPending(club, userId);
    }

    /** 发布“新入社申请”事件，由 MQ 消费者异步通知社长 */
    private void publishJoinPending(Club club, Long applicantId) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("clubId", club.getId());
        payload.put("clubName", club.getName());
        payload.put("leaderId", club.getLeaderId());
        payload.put("userId", applicantId);
        payload.put("applicantName", UserContext.getUsername());
        payload.put("result", "PENDING");
        eventPublisher.publish("CLUB_JOIN_EVENT", club.getLeaderId(), payload);
    }

    @Override
    @Transactional
    public void approveMember(Long clubId, Long memberId, boolean pass) {
        Club club = getClub(clubId);
        if (!isLeaderOrAdmin(club)) {
            throw new BusinessException("仅社长或管理员可审批入社申请");
        }
        if (!"APPROVED".equals(club.getStatus())) {
            throw new BusinessException("社团未处于正常状态，不能审批成员");
        }
        ClubMember member = clubMemberMapper.selectById(memberId);
        if (member == null || !member.getClubId().equals(clubId)) {
            throw new BusinessException("成员记录不存在");
        }
        if ("LEADER".equals(member.getRole())) {
            throw new BusinessException("社长不可被审批或移除");
        }
        if (!"PENDING".equals(member.getStatus())) {
            throw new BusinessException("该申请已处理");
        }
        member.setStatus(pass ? "APPROVED" : "REJECTED");
        clubMemberMapper.updateById(member);
        if (pass) {
            // 通过后才真正计入成员数：SQL 原子 +1，避免并发审批丢更新
            clubMapper.update(null,
                    new UpdateWrapper<Club>()
                            .eq("id", clubId)
                            .setSql("member_count = IFNULL(member_count, 1) + 1")
                            .set("update_time", LocalDateTime.now()));
        }
        // 异步通知申请人审批结果
        Map<String, Object> payload = new HashMap<>();
        payload.put("clubId", clubId);
        payload.put("clubName", club.getName());
        payload.put("memberId", memberId);
        payload.put("userId", member.getUserId());
        payload.put("result", pass ? "APPROVED" : "REJECTED");
        eventPublisher.publish("CLUB_JOIN_EVENT", member.getUserId(), payload);
    }

    @Override
    @Transactional
    public void removeMember(Long clubId, Long memberId) {
        Club club = getClub(clubId);
        if (!isLeaderOrAdmin(club)) {
            throw new BusinessException("仅社长或管理员可移除成员");
        }
        ClubMember member = clubMemberMapper.selectById(memberId);
        if (member == null || !member.getClubId().equals(clubId)) {
            throw new BusinessException("成员记录不存在");
        }
        if ("LEADER".equals(member.getRole())) {
            throw new BusinessException("社长不可被移除");
        }
        boolean wasApproved = "APPROVED".equals(member.getStatus());
        clubMemberMapper.deleteById(memberId);
        if (wasApproved) {
            // 原子 -1 且不低于 1（社长始终在社）
            clubMapper.update(null,
                    new UpdateWrapper<Club>()
                            .eq("id", clubId)
                            .setSql("member_count = GREATEST(IFNULL(member_count, 1) - 1, 1)")
                            .set("update_time", LocalDateTime.now()));
        }
    }

    @Override
    @Transactional
    public void leave(Long clubId) {
        Long userId = UserContext.getUserId();
        ClubMember member = clubMemberMapper.selectOne(
                new LambdaQueryWrapper<ClubMember>()
                        .eq(ClubMember::getClubId, clubId)
                        .eq(ClubMember::getUserId, userId));
        if (member == null) {
            throw new BusinessException("您不在该社团中");
        }
        if ("LEADER".equals(member.getRole())) {
            throw new BusinessException("社长不可退出社团，可解散社团");
        }
        clubMemberMapper.deleteById(member.getId());
        if ("APPROVED".equals(member.getStatus())) {
            getClub(clubId);
            clubMapper.update(null,
                    new UpdateWrapper<Club>()
                            .eq("id", clubId)
                            .setSql("member_count = GREATEST(IFNULL(member_count, 1) - 1, 1)")
                            .set("update_time", LocalDateTime.now()));
        }
    }

    @Override
    public ClubPost publishPost(ClubPost post) {
        Club club = getClub(post.getClubId());
        if (!isLeaderOrAdmin(club) && !isApprovedMember(post.getClubId(), post.getUserId())) {
            throw new BusinessException("仅社团成员可发布动态");
        }
        if (!StringUtils.hasText(post.getTitle()) && !StringUtils.hasText(post.getContent())) {
            throw new BusinessException("动态内容不能为空");
        }
        post.setCreateTime(LocalDateTime.now());
        clubPostMapper.insert(post);
        return post;
    }

    @Override
    public List<ClubPost> posts(Long clubId) {
        return clubPostMapper.selectList(
                new LambdaQueryWrapper<ClubPost>()
                        .eq(ClubPost::getClubId, clubId)
                        .orderByDesc(ClubPost::getCreateTime));
    }

    @Override
    public List<Map<String, Object>> myJoins(Long userId) {
        List<ClubMember> members = clubMemberMapper.selectList(
                new LambdaQueryWrapper<ClubMember>().eq(ClubMember::getUserId, userId));
        return members.stream().map(m -> {
            Club club = clubMapper.selectById(m.getClubId());
            Map<String, Object> map = new HashMap<>();
            map.put("clubId", m.getClubId());
            map.put("clubName", club != null ? club.getName() : "已删除");
            map.put("role", m.getRole());
            map.put("status", m.getStatus());
            map.put("joinTime", m.getJoinTime());
            return map;
        }).toList();
    }
}