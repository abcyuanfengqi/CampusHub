package com.campushub;

import com.campushub.common.event.EventPublisher;
import com.campushub.common.exception.BusinessException;
import com.campushub.common.utils.UserContext;
import com.campushub.modules.lostfound.entity.LostFound;
import com.campushub.modules.lostfound.mapper.LostFoundMapper;
import com.campushub.modules.lostfound.service.impl.LostFoundServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * 失物招领模块单元测试（状态机 + 权限 + 通知事件）
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class LostFoundServiceImplTest {

    @Mock LostFoundMapper lostFoundMapper;
    @Mock EventPublisher eventPublisher;

    private LostFoundServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new LostFoundServiceImpl(lostFoundMapper, eventPublisher);
        // 当前登录用户 3，发布者是 9（避免"自己认领自己的记录"）
        UserContext.set(3L, "student", "STUDENT");
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    private LostFound buildPending() {
        LostFound lf = new LostFound();
        lf.setId(1L);
        lf.setType("LOST");
        lf.setTitle("蓝色校园卡");
        lf.setStatus("PENDING");
        lf.setPublisherId(9L);
        return lf;
    }

    @Test
    @DisplayName("认领后状态变为 CLAIMED 并记录认领人、发布通知事件")
    void claimSetsClaimedAndNotifiesPublisher() {
        when(lostFoundMapper.selectById(1L)).thenReturn(buildPending());
        LostFound claimed = service.claim(1L);
        assertEquals("CLAIMED", claimed.getStatus());
        assertEquals(3L, claimed.getFinderId());
        verify(eventPublisher, times(1)).publish(eq("LOSTFOUND_CLAIM_EVENT"), eq(9L), any());
    }

    @Test
    @DisplayName("已处理记录不可重复认领")
    void claimRejectedWhenAlreadyProcessed() {
        LostFound lf = buildPending();
        lf.setStatus("CLAIMED");
        when(lostFoundMapper.selectById(1L)).thenReturn(lf);
        assertThrows(BusinessException.class, () -> service.claim(1L));
    }

    @Test
    @DisplayName("不能认领自己发布的记录")
    void claimRejectedWhenOwnRecord() {
        LostFound lf = buildPending();
        lf.setPublisherId(3L);
        when(lostFoundMapper.selectById(1L)).thenReturn(lf);
        assertThrows(BusinessException.class, () -> service.claim(1L));
    }

    @Test
    @DisplayName("发布人可以将 PENDING 记录直接结案为 RESOLVED")
    void publisherCanResolvePendingRecord() {
        when(lostFoundMapper.selectById(1L)).thenReturn(buildPending());
        UserContext.set(9L, "publisher", "STUDENT");
        LostFound resolved = service.resolve(1L);
        assertEquals("RESOLVED", resolved.getStatus());
    }

    @Test
    @DisplayName("非发布人且非管理员不能结案（越权校验）")
    void nonPublisherCannotResolve() {
        when(lostFoundMapper.selectById(1L)).thenReturn(buildPending());
        assertThrows(BusinessException.class, () -> service.resolve(1L));
    }

    @Test
    @DisplayName("超期 30 天自动归档返回受影响条数")
    void archiveExpiredReturnsUpdatedRows() {
        when(lostFoundMapper.update(isNull(), any())).thenReturn(2);
        assertEquals(2, service.archiveExpired());
    }
}