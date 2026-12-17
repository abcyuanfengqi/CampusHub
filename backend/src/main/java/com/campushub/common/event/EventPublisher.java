package com.campushub.common.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Map;
import java.util.UUID;

/**
 * 领域事件发布器（ADR-006）
 * <p>
 * 关键约束：<b>必须在业务事务提交之后才真正发送</b>。
 * <p>
 * 为什么不能直接发？数据库和消息队列是两个系统，没有共同事务：
 * <ol>
 *   <li>先发消息、后写库：消息发出去了，写库失败回滚 → 用户收到"报名成功"通知，实际没报上；</li>
 *   <li>先写库、后发消息：写库成功、发消息失败 → 数据在，但没人收到通知（可接受，记为降级）。</li>
 * </ol>
 * 所以采用第二种顺序，并借助 Spring 的事务同步器把发送动作挂到 {@code afterCommit}：
 * 事务提交成功才发，回滚就自动丢弃，从根上消除"假通知"。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EventPublisher {

    public static final String EXCHANGE = "campushub.exchange";
    public static final String ROUTE_REGISTRATION = "campushub.registration";
    public static final String ROUTE_CLUB = "campushub.club";
    public static final String ROUTE_TRADE = "campushub.trade";

    private final RabbitTemplate rabbitTemplate;

    /**
     * 发布事件：处于事务中则延迟到提交后发送，否则立即发送
     */
    public void publish(String type, Long sourceUserId, Map<String, Object> payload) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            // 有活动事务：登记一个回调，事务提交（afterCommit）时才真正投递
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    doPublish(type, sourceUserId, payload);
                }
            });
            log.debug("事件已挂起到事务提交后发送: type={}", type);
        } else {
            // 没有事务（例如定时任务里调用）就直接发，行为与之前一致
            doPublish(type, sourceUserId, payload);
        }
    }

    /**
     * 真正的投递动作
     */
    private void doPublish(String type, Long sourceUserId, Map<String, Object> payload) {
        String route = switch (type) {
            case "REGISTRATION_EVENT" -> ROUTE_REGISTRATION;
            case "CLUB_APPROVED_EVENT", "CLUB_JOIN_EVENT", "TEAM_JOIN_EVENT" -> ROUTE_CLUB;
            case "TRADE_EVENT", "SECONDHAND_RESERVED_EVENT", "LOSTFOUND_CLAIM_EVENT" -> ROUTE_TRADE;
            default -> null;
        };
        if (route == null) {
            // 未知事件类型不投递，避免被错误路由到其他队列
            log.warn("未知事件类型，已跳过发布: type={}", type);
            return;
        }
        DomainEvent event = DomainEvent.of(UUID.randomUUID().toString(), type, sourceUserId, payload);
        try {
            rabbitTemplate.convertAndSend(EXCHANGE, route, event);
            log.info("事件已发布: type={}, route={}, eventId={}", type, route, event.getEventId());
        } catch (Exception e) {
            // 异步通知失败不影响主流程（降级：记日志，稍后可重发）
            log.error("事件发布失败: type={}, error={}", type, e.getMessage(), e);
        }
    }
}