package com.campushub.common.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * 领域事件（跨模块异步消息载体，ADR-006）
 * 通过 RabbitMQ 发布：活动报名/社团审批/二手成交
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DomainEvent implements Serializable {

    private String eventId;          // 事件唯一ID（消费幂等）
    private String type;             // REGISTRATION_EVENT / CLUB_APPROVED_EVENT / TRADE_EVENT
    private Long sourceUserId;       // 触发事件的用户
    private Map<String, Object> payload; // 事件载荷
    private LocalDateTime occurredAt;    // 发生时间

    public static DomainEvent of(String eventId, String type, Long sourceUserId, Map<String, Object> payload) {
        return new DomainEvent(eventId, type, sourceUserId, payload, LocalDateTime.now());
    }

    /**
     * 从 payload 中安全读取 Long 型字段
     * <p>
     * 为什么必须这么取：payload 是 {@code Map<String, Object>}，
     * 生产者放进去的是 Long，但消息经过 Jackson 序列化 → RabbitMQ → 反序列化后，
     * JSON 里没有类型信息，小数字会被还原成 <b>Integer</b>。
     * 此时直接 {@code (Long) payload.get("userId")} 会抛
     * {@code ClassCastException: Integer cannot be cast to Long}，
     * 而这类异常发生在 MQ 监听线程里，主流程完全感知不到，消息会被直接拒收进死信队列。
     * <p>
     * 所以统一走 Number.longValue()，Integer/Long/BigInteger 都能正确转换。
     *
     * @return 转换后的 Long；字段不存在或无法解析时返回 null
     */
    public Long getLong(String key) {
        Object value = payload == null ? null : payload.get(key);
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.valueOf(value.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
