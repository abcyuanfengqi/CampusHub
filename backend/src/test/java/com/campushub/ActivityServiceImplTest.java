package com.campushub;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campushub.common.event.EventPublisher;
import com.campushub.common.exception.BusinessException;
import com.campushub.common.utils.UserContext;
import com.campushub.modules.activity.entity.Activity;
import com.campushub.modules.activity.entity.ActivityRegistration;
import com.campushub.modules.activity.mapper.ActivityCheckinMapper;
import com.campushub.modules.activity.mapper.ActivityMapper;
import com.campushub.modules.activity.mapper.ActivityRegistrationMapper;
import com.campushub.modules.activity.service.impl.ActivityServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * 活动模块单元测试（状态机 + Redis 并发控制 + 签到码校验 + 权限）
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ActivityServiceImplTest {

    @Mock ActivityMapper activityMapper;
    @Mock ActivityRegistrationMapper registrationMapper;
    @Mock ActivityCheckinMapper checkinMapper;
    @Mock StringRedisTemplate redisTemplate;
    @Mock EventPublisher eventPublisher;
    @Mock ValueOperations<String, String> valueOperations;

    private ActivityServiceImpl activityService;

    @BeforeEach
    void setUp() {
        activityService = new ActivityServiceImpl(activityMapper, registrationMapper, checkinMapper,
                redisTemplate, eventPublisher);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        UserContext.set(2L, "student", "STUDENT");
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    private Activity buildRegisteringActivity(int max) {
        Activity a = new Activity();
        a.setId(1L);
        a.setTitle("篮球赛");
        a.setStatus("REGISTERING");
        a.setMaxParticipants(max);
        a.setCurrentParticipants(0);
        a.setOrganizerId(1L);
        return a;
    }

    @Test
    @DisplayName("报名成功返回 REGISTERED 并发布 REGISTRATION_EVENT")
    void registerSuccess() {
        when(activityMapper.selectById(1L)).thenReturn(buildRegisteringActivity(100));
        when(registrationMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);
        when(valueOperations.increment(anyString())).thenReturn(1L);
        when(registrationMapper.insert(any(ActivityRegistration.class))).thenReturn(1);

        var result = activityService.register(1L);
        assertEquals("REGISTERED", result.get("status"));
        verify(eventPublisher, times(1)).publish(eq("REGISTRATION_EVENT"), eq(2L), any());
    }

    @Test
    @DisplayName("活动非 REGISTERING 状态时报名被拒绝")
    void registerRejectedWhenNotRegistering() {
        Activity a = buildRegisteringActivity(100);
        a.setStatus("DRAFT");
        when(activityMapper.selectById(1L)).thenReturn(a);
        assertThrows(BusinessException.class, () -> activityService.register(1L));
        verify(valueOperations, never()).increment(anyString());
    }

    @Test
    @DisplayName("名额耗尽时报名被拒绝并回滚 Redis 计数")
    void registerRejectedWhenFull() {
        when(activityMapper.selectById(1L)).thenReturn(buildRegisteringActivity(2));
        when(registrationMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);
        when(valueOperations.increment(anyString())).thenReturn(3L);  // 超上限
        assertThrows(BusinessException.class, () -> activityService.register(1L));
        verify(valueOperations, times(1)).decrement(anyString());
    }

    @Test
    @DisplayName("重复报名被拦截")
    void registerRejectedWhenDuplicate() {
        when(activityMapper.selectById(1L)).thenReturn(buildRegisteringActivity(100));
        ActivityRegistration exist = new ActivityRegistration();
        exist.setStatus("REGISTERED");
        when(registrationMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(exist);
        assertThrows(BusinessException.class, () -> activityService.register(1L));
    }

    @Test
    @DisplayName("取消报名后可以重新报名（复用原记录）")
    void registerAgainAfterCancel() {
        when(activityMapper.selectById(1L)).thenReturn(buildRegisteringActivity(100));
        ActivityRegistration exist = new ActivityRegistration();
        exist.setId(8L);
        exist.setStatus("CANCELLED");
        when(registrationMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(exist);
        when(valueOperations.increment(anyString())).thenReturn(1L);

        var result = activityService.register(1L);
        assertEquals("REGISTERED", result.get("status"));
        verify(registrationMapper, times(1)).updateById(any(ActivityRegistration.class));
        verify(registrationMapper, never()).insert(any(ActivityRegistration.class));
    }

    @Test
    @DisplayName("Redis 计数 Key 不存在时按 DB 当前人数初始化，避免覆盖真实人数")
    void registerInitializesRedisCountFromDbWhenKeyMissing() {
        Activity a = buildRegisteringActivity(100);
        a.setCurrentParticipants(5);
        when(activityMapper.selectById(1L)).thenReturn(a);
        when(registrationMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);
        when(redisTemplate.hasKey("activity:count:1")).thenReturn(false);
        when(valueOperations.setIfAbsent("activity:count:1", "5")).thenReturn(true);
        when(valueOperations.increment(anyString())).thenReturn(6L);

        activityService.register(1L);

        verify(valueOperations, times(1)).setIfAbsent("activity:count:1", "5");
    }

    @Test
    @DisplayName("取消报名时 MySQL 人数与 Redis 计数同时归还")
    void cancelRegistrationRestoresBothDbAndRedis() {
        when(activityMapper.selectById(1L)).thenReturn(buildRegisteringActivity(100));
        ActivityRegistration reg = new ActivityRegistration();
        reg.setId(3L);
        reg.setStatus("REGISTERED");
        when(registrationMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(reg);
        when(valueOperations.decrement("activity:count:1")).thenReturn(0L);

        activityService.cancelRegistration(1L);

        verify(activityMapper, times(1)).update(isNull(), any());
        verify(valueOperations, times(1)).decrement("activity:count:1");
        assertEquals("CANCELLED", reg.getStatus());
    }

    @Test
    @DisplayName("非组织者不能发布/取消活动（越权校验）")
    void nonOrganizerCannotPublish() {
        Activity a = buildRegisteringActivity(100);
        a.setStatus("DRAFT");
        a.setOrganizerId(99L);
        when(activityMapper.selectById(1L)).thenReturn(a);

        assertThrows(BusinessException.class, () -> activityService.publish(1L));
        assertThrows(BusinessException.class, () -> activityService.cancel(1L));
    }

    @Test
    @DisplayName("未报名签到被拒绝")
    void checkInRejectedWhenNotRegistered() {
        Activity a = buildRegisteringActivity(100);
        a.setStatus("IN_PROGRESS");
        when(activityMapper.selectById(1L)).thenReturn(a);
        when(registrationMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(0L);
        assertThrows(BusinessException.class, () -> activityService.checkIn(1L, "123456"));
    }

    @Test
    @DisplayName("签到码错误被拒绝")
    void checkInRejectedWhenCodeWrong() {
        Activity a = buildRegisteringActivity(100);
        a.setStatus("IN_PROGRESS");
        when(activityMapper.selectById(1L)).thenReturn(a);
        when(registrationMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(1L);
        when(valueOperations.get("activity:checkin:code:1")).thenReturn("123456");

        BusinessException e = assertThrows(BusinessException.class,
                () -> activityService.checkIn(1L, "000000"));
        assertTrue(e.getMessage().contains("签到码错误"));
        verify(checkinMapper, never()).insert(any());
    }

    @Test
    @DisplayName("签到码正确且未签到时签到成功")
    void checkInSuccessWithValidCode() {
        Activity a = buildRegisteringActivity(100);
        a.setStatus("IN_PROGRESS");
        when(activityMapper.selectById(1L)).thenReturn(a);
        when(registrationMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(1L);
        when(valueOperations.get("activity:checkin:code:1")).thenReturn("123456");
        when(checkinMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(0L);
        when(checkinMapper.insert(any())).thenReturn(1);

        var result = activityService.checkIn(1L, "123456");
        assertEquals("CHECKED_IN", result.get("status"));
        verify(checkinMapper, times(1)).insert(any());
    }

    @Test
    @DisplayName("已签到重复签到被拒绝")
    void checkInRejectedWhenAlreadyCheckedIn() {
        Activity a = buildRegisteringActivity(100);
        a.setStatus("IN_PROGRESS");
        when(activityMapper.selectById(1L)).thenReturn(a);
        when(registrationMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(1L);
        when(valueOperations.get("activity:checkin:code:1")).thenReturn("123456");
        when(checkinMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(1L);
        assertThrows(BusinessException.class, () -> activityService.checkIn(1L, "123456"));
    }

    @Test
    @DisplayName("报名事务回滚时应归还 Redis 名额")
    void registerRollbackRestoresQuota() {
        when(activityMapper.selectById(1L)).thenReturn(buildRegisteringActivity(100));
        when(registrationMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);
        when(valueOperations.increment(anyString())).thenReturn(1L);
        when(registrationMapper.insert(any(ActivityRegistration.class)))
                .thenThrow(new RuntimeException("模拟数据库异常"));

        TransactionSynchronizationManager.initSynchronization();
        try {
            assertThrows(RuntimeException.class, () -> activityService.register(1L));
            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
            verify(valueOperations, times(1)).decrement("activity:count:1");
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    @DisplayName("报名事务提交时不应归还名额")
    void registerCommitDoesNotRestoreQuota() {
        when(activityMapper.selectById(1L)).thenReturn(buildRegisteringActivity(100));
        when(registrationMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);
        when(valueOperations.increment(anyString())).thenReturn(1L);
        when(registrationMapper.insert(any(ActivityRegistration.class))).thenReturn(1);

        TransactionSynchronizationManager.initSynchronization();
        try {
            activityService.register(1L);
            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_COMMITTED));
            verify(valueOperations, never()).decrement(anyString());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    @DisplayName("活动不在报名阶段时不能取消报名")
    void cancelRegistrationRejectedWhenNotRegistering() {
        Activity a = buildRegisteringActivity(100);
        a.setStatus("IN_PROGRESS");
        when(activityMapper.selectById(1L)).thenReturn(a);
        BusinessException e = assertThrows(BusinessException.class,
                () -> activityService.cancelRegistration(1L));
        assertTrue(e.getMessage().contains("不在报名阶段"));
        verify(registrationMapper, never()).updateById(any());
    }

    @Test
    @DisplayName("已签到的报名不能取消")
    void cancelRegistrationRejectedWhenCheckedIn() {
        Activity a = buildRegisteringActivity(100);
        when(activityMapper.selectById(1L)).thenReturn(a);
        ActivityRegistration reg = new ActivityRegistration();
        reg.setStatus("CHECKED_IN");
        when(registrationMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(reg);
        BusinessException e = assertThrows(BusinessException.class,
                () -> activityService.cancelRegistration(1L));
        assertTrue(e.getMessage().contains("已签到"));
    }

    @Test
    @DisplayName("草稿活动对非组织者不可见（未发布内容不外泄）")
    void draftActivityHiddenFromNonOrganizer() {
        Activity a = buildRegisteringActivity(100);
        a.setStatus("DRAFT");
        a.setOrganizerId(99L);
        when(activityMapper.selectById(1L)).thenReturn(a);
        BusinessException e = assertThrows(BusinessException.class, () -> activityService.getActivity(1L));
        assertTrue(e.getMessage().contains("尚未发布"));
    }
}