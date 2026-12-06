package com.campushub;

import com.campushub.common.event.DomainEvent;
import com.campushub.modules.notify.consumer.NotificationConsumer;
import com.campushub.modules.notify.service.NotifyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 消息消费者回归测试
 * <p>
 * 这里专门复现曾经踩到的坑：payload 经 JSON 反序列化后数字变成 Integer，
 * 老代码 {@code (Long) payload.get("userId")} 会抛 ClassCastException。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class NotificationConsumerTest {

    @Mock NotifyService notifyService;

    private NotificationConsumer consumer;

    @BeforeEach
    void setUp() {
        consumer = new NotificationConsumer(notifyService);
    }

    /**
     * 模拟 MQ 反序列化后的真实形态：所有数字都是 Integer
     */
    private DomainEvent integerPayloadEvent(String eventId) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("activityId", 5);          // Integer，不是 Long
        payload.put("activityTitle", "篮球赛");
        payload.put("userId", 2);              // Integer，不是 Long
        return DomainEvent.of(eventId, "REGISTRATION_EVENT", 2L, payload);
    }

    @Test
    void Integer型payload不应抛类型转换异常() {
        assertDoesNotThrow(() -> consumer.onRegistration(integerPayloadEvent("e-1")));
        verify(notifyService, times(1))
                .send(eq(2L), eq("报名成功"), contains("篮球赛"), eq("ACTIVITY_REMIND"), eq(5L));
    }

    @Test
    void 同一事件重复投递只消费一次() {
        DomainEvent event = integerPayloadEvent("dup-1");
        consumer.onRegistration(event);
        consumer.onRegistration(event);

        verify(notifyService, times(1)).send(anyLong(), anyString(), anyString(), anyString(), anyLong());
    }

    @Test
    void 二手成交事件应给买卖双方各发一条通知() {
        Map<String, Object> payload = new HashMap<>();
        payload.put("sellerId", 1);
        payload.put("buyerId", 2);
        payload.put("itemId", 9);
        payload.put("title", "高数教材");

        consumer.onTrade(DomainEvent.of("trade-1", "TRADE_EVENT", 1L, payload));

        verify(notifyService, times(1)).send(eq(1L), eq("二手成交"), contains("高数教材"), eq("TRADE"), eq(9L));
        verify(notifyService, times(1)).send(eq(2L), eq("交易成功"), contains("高数教材"), eq("TRADE"), eq(9L));
    }

    @Test
    void getLong兼容Long与字符串类型() {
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
}