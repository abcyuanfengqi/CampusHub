package com.campushub;

import com.campushub.common.event.DomainEvent;
import com.campushub.modules.notify.consumer.NotificationConsumer;
import com.campushub.modules.notify.service.NotifyService;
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

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 消息消费者回归测试
 * <p>
 * 复现两个真实踩到的坑：
 * 1. payload 经 JSON 反序列化后数字变成 Integer，强转 Long 会抛 ClassCastException；
 * 2. 幂等表改为 Redis SETNX + TTL（替代无界 ConcurrentHashMap）。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class NotificationConsumerTest {

    @Mock NotifyService notifyService;
    @Mock StringRedisTemplate redisTemplate;
    @Mock ValueOperations<String, String> valueOperations;

    private NotificationConsumer consumer;

    @BeforeEach
    void setUp() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        // 默认：第一次消费（SETNX 成功）
        when(valueOperations.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);
        consumer = new NotificationConsumer(notifyService, redisTemplate);
    }

    /** 模拟 MQ 反序列化后的真实形态：所有数字都是 Integer */
    private DomainEvent integerPayloadEvent(String eventId) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("activityId", 5);          // Integer，不是 Long
        payload.put("activityTitle", "篮球赛");
        payload.put("userId", 2);              // Integer，不是 Long
        return DomainEvent.of(eventId, "REGISTRATION_EVENT", 2L, payload);
    }

    @Test
    @DisplayName("Integer 型 payload 不应抛类型转换异常")
    void integerPayloadShouldNotThrowClassCastException() {
        assertDoesNotThrow(() -> consumer.onRegistration(integerPayloadEvent("e-1")));
        verify(notifyService, times(1))
                .send(eq(2L), eq("报名成功"), contains("篮球赛"), eq("ACTIVITY_REMIND"), eq(5L));
    }

    @Test
    @DisplayName("同一事件重复投递只消费一次（Redis SETNX 幂等）")
    void duplicateEventConsumedOnlyOnce() {
        // 第一次 SETNX 成功，第二次失败
        when(valueOperations.setIfAbsent(anyString(), anyString(), any(Duration.class)))
                .thenReturn(true, false);
        DomainEvent event = integerPayloadEvent("dup-1");
        consumer.onRegistration(event);
        consumer.onRegistration(event);

        verify(notifyService, times(1)).send(anyLong(), anyString(), anyString(), anyString(), anyLong());
        verify(valueOperations, times(2)).setIfAbsent(eq("notify:event:dup-1"), eq("1"), any(Duration.class));
    }

    @Test
    @DisplayName("二手成交事件应给买卖双方各发一条通知")
    void tradeEventNotifiesBothSides() {
        Map<String, Object> payload = new HashMap<>();
        payload.put("sellerId", 1);
        payload.put("buyerId", 2);
        payload.put("itemId", 9);
        payload.put("title", "高数教材");

        consumer.onTradeEvent(DomainEvent.of("trade-1", "TRADE_EVENT", 1L, payload));

        verify(notifyService, times(1)).send(eq(1L), eq("二手成交"), contains("高数教材"), eq("TRADE"), eq(9L));
        verify(notifyService, times(1)).send(eq(2L), eq("交易成功"), contains("高数教材"), eq("TRADE"), eq(9L));
    }

    @Test
    @DisplayName("入社审批结果事件通知申请人")
    void clubJoinEventNotifiesApplicant() {
        Map<String, Object> payload = new HashMap<>();
        payload.put("clubId", 3);
        payload.put("clubName", "摄影协会");
        payload.put("userId", 7);
        payload.put("result", "APPROVED");

        consumer.onClubEvent(DomainEvent.of("club-join-1", "CLUB_JOIN_EVENT", 7L, payload));

        verify(notifyService, times(1)).send(eq(7L), eq("入社申请结果"), contains("摄影协会"), eq("CLUB_JOIN"), eq(3L));
    }

    @Test
    @DisplayName("失物认领事件通知发布者")
    void lostFoundClaimEventNotifiesPublisher() {
        Map<String, Object> payload = new HashMap<>();
        payload.put("lostFoundId", 4);
        payload.put("title", "饭卡");
        payload.put("publisherId", 8);

        consumer.onTradeEvent(DomainEvent.of("lf-1", "LOSTFOUND_CLAIM_EVENT", 8L, payload));

        verify(notifyService, times(1)).send(eq(8L), eq("失物招领新进展"), contains("饭卡"), eq("LOST_FOUND"), eq(4L));
    }

    @Test
    @DisplayName("getLong 兼容 Long / Integer / String / null")
    void getLongCompatibleWithVariousTypes() {
        Map<String, Object> payload = new HashMap<>();
        payload.put("a", 10L);
        payload.put("b", "20");
        payload.put("c", 30);
        payload.put("d", null);
        DomainEvent event = DomainEvent.of("x", "TEST", 1L, payload);

        assertEquals(10L, event.getLong("a"));
        assertEquals(20L, event.getLong("b"));
        assertEquals(30L, event.getLong("c"));
        assertNull(event.getLong("d"));
        assertNull(event.getLong("not-exist"));
    }

    @Test
    @DisplayName("消费失败时释放幂等键，MQ 重试才能再次消费")
    void failedConsumptionReleasesIdempotentKey() {
        doThrow(new RuntimeException("模拟数据库异常"))
                .when(notifyService).send(anyLong(), anyString(), anyString(), anyString(), anyLong());

        DomainEvent event = integerPayloadEvent("retry-1");
        assertThrows(RuntimeException.class, () -> consumer.onRegistration(event));

        verify(redisTemplate, times(1)).delete("notify:event:retry-1");
    }
}