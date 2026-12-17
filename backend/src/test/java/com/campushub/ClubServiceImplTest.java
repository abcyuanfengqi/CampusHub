package com.campushub;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.campushub.common.event.EventPublisher;
import com.campushub.common.exception.BusinessException;
import com.campushub.common.utils.UserContext;
import com.campushub.modules.club.entity.Club;
import com.campushub.modules.club.entity.ClubMember;
import com.campushub.modules.club.mapper.ClubMapper;
import com.campushub.modules.club.mapper.ClubMemberMapper;
import com.campushub.modules.club.mapper.ClubPostMapper;
import com.campushub.modules.club.service.impl.ClubServiceImpl;
import com.campushub.modules.user.service.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * 社团模块单元测试（状态机 + 招新审批流 + 越权校验）
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ClubServiceImplTest {

    @Mock ClubMapper clubMapper;
    @Mock ClubMemberMapper clubMemberMapper;
    @Mock ClubPostMapper clubPostMapper;
    @Mock EventPublisher eventPublisher;
    @Mock UserService userService;

    private ClubServiceImpl clubService;

    @BeforeEach
    void setUp() {
        clubService = new ClubServiceImpl(clubMapper, clubMemberMapper, clubPostMapper, eventPublisher, userService);
        UserContext.set(1L, "leader", "CLUB_LEADER");
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    private Club club(Long id, String status, Long leaderId) {
        Club c = new Club();
        c.setId(id);
        c.setName("计算机协会");
        c.setLeaderId(leaderId);
        c.setStatus(status);
        c.setMemberCount(1);
        return c;
    }

    @Test
    @DisplayName("创建社团初始状态为 PENDING，创建人自动成为社长")
    void createClubSetsPendingAndLeaderMember() {
        when(clubMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(0L);
        Club club = new Club();
        club.setName("计算机协会");
        club.setLeaderId(1L);
        Club created = clubService.createClub(club);
        assertEquals("PENDING", created.getStatus());
        assertEquals(Integer.valueOf(1), created.getMemberCount());
        verify(clubMapper, times(1)).insert(any(Club.class));
        verify(clubMemberMapper, times(1)).insert(any(ClubMember.class));
    }

    @Test
    @DisplayName("社团重名创建被拒绝")
    void createClubRejectsDuplicateName() {
        when(clubMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(1L);
        Club club = new Club();
        club.setName("计算机协会");
        assertThrows(BusinessException.class, () -> clubService.createClub(club));
    }

    @Test
    @DisplayName("管理员审批通过后状态变为 APPROVED 并发布通知事件")
    void approveClubChangesStatusAndPublishesEvent() {
        when(clubMapper.selectById(1L)).thenReturn(club(1L, "PENDING", 1L));
        Club approved = clubService.approve(1L, true, "同意");
        assertEquals("APPROVED", approved.getStatus());
        verify(eventPublisher, times(1)).publish(eq("CLUB_APPROVED_EVENT"), any(), any());
    }

    @Test
    @DisplayName("非 PENDING 状态不允许审批")
    void approveRejectsNonPending() {
        when(clubMapper.selectById(1L)).thenReturn(club(1L, "APPROVED", 1L));
        assertThrows(BusinessException.class, () -> clubService.approve(1L, true, null));
    }

    @Test
    @DisplayName("社长可以解散自己的社团")
    void leaderCanDisbandClub() {
        when(clubMapper.selectById(1L)).thenReturn(club(1L, "APPROVED", 1L));
        Club disbanded = clubService.disband(1L);
        assertEquals("DISBANDED", disbanded.getStatus());
    }

    @Test
    @DisplayName("非社长且非管理员不能解散社团（越权校验）")
    void nonLeaderCannotDisbandClub() {
        when(clubMapper.selectById(1L)).thenReturn(club(1L, "APPROVED", 99L));
        UserContext.set(2L, "student", "STUDENT");
        assertThrows(BusinessException.class, () -> clubService.disband(1L));
    }

    @Test
    @DisplayName("申请入社状态为 PENDING 且不增加成员数（招新审批流第一步）")
    void applyJoinCreatesPendingApplication() {
        when(clubMapper.selectById(1L)).thenReturn(club(1L, "APPROVED", 99L));
        when(clubMemberMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);
        UserContext.set(2L, "student", "STUDENT");

        clubService.applyJoin(1L, "喜欢编程");

        ArgumentCaptor<ClubMember> captor = ArgumentCaptor.forClass(ClubMember.class);
        verify(clubMemberMapper).insert(captor.capture());
        assertEquals("PENDING", captor.getValue().getStatus());
        assertEquals("喜欢编程", captor.getValue().getApplyReason());
        verify(clubMapper, never()).updateById(any(Club.class));
    }

    @Test
    @DisplayName("仅社长或管理员可审批入社申请")
    void onlyLeaderCanApproveMember() {
        when(clubMapper.selectById(1L)).thenReturn(club(1L, "APPROVED", 99L));
        UserContext.set(2L, "student", "STUDENT");
        assertThrows(BusinessException.class, () -> clubService.approveMember(1L, 5L, true));
    }

    @Test
    @DisplayName("社长通过入社申请后成员数原子 +1 并通知申请人")
    void approveMemberIncrementsCountAndNotifies() {
        Club c = club(1L, "APPROVED", 1L);
        when(clubMapper.selectById(1L)).thenReturn(c);
        ClubMember m = new ClubMember();
        m.setId(5L);
        m.setClubId(1L);
        m.setUserId(2L);
        m.setRole("MEMBER");
        m.setStatus("PENDING");
        when(clubMemberMapper.selectById(5L)).thenReturn(m);

        clubService.approveMember(1L, 5L, true);

        assertEquals("APPROVED", m.getStatus());
        // 成员数改用 SQL 原子自增（member_count = member_count + 1），不再读改写实体
        verify(clubMapper, times(1)).update(org.mockito.ArgumentMatchers.isNull(), any(UpdateWrapper.class));
        verify(eventPublisher, times(1)).publish(eq("CLUB_JOIN_EVENT"), eq(2L), any());
    }

    @Test
    @DisplayName("社团审批通过后自动把创建人升级为社长角色")
    void approveClubPromotesLeaderRole() {
        when(clubMapper.selectById(1L)).thenReturn(club(1L, "PENDING", 7L));
        clubService.approve(1L, true, "同意");
        verify(userService, times(1)).promoteToClubLeader(7L);
    }

    @Test
    @DisplayName("社团未处于 APPROVED 状态时不能审批成员")
    void approveMemberRejectedWhenClubNotApproved() {
        when(clubMapper.selectById(1L)).thenReturn(club(1L, "PENDING", 1L));
        assertThrows(BusinessException.class, () -> clubService.approveMember(1L, 5L, true));
    }
}