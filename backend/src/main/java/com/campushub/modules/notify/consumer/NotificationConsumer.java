package com.campushub.modules.notify.consumer;

import com.campushub.common.event.DomainEvent;
import com.campushub.modules.notify.service.NotifyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;

/**
 * 消息消费者（ADR-006）
 * 消费领域事件 → 写站内消息；失败重试 3 次后进死信队列
 * 幂等：Redis SETNX + TTL（24h），重启不丢失、不会无限增长 OOM
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationConsumer {

    private static final String IDEMPOTENT_KEY_PREFIX = "notify:event:";

    private final NotifyService notifyService;
    private final StringRedisTemplate redisTemplate;

    @RabbitListener(queues = "queue.campus.registration")
    public void onRegistration(DomainEvent event) {
        process(event);
    }

    @RabbitListener(queues = "queue.campus.club")
    public void onClubEvent(DomainEvent event) {
        process(event);
    }

    @RabbitListener(queues = "queue.campus.trade")
    public void onTradeEvent(DomainEvent event) {
        process(event);
    }

    private void process(DomainEvent event) {
        // 幂等校验：同一 eventId 24 小时内只消费一次
        Boolean first = redisTemplate.opsForValue()
                .setIfAbsent(IDEMPOTENT_KEY_PREFIX + event.getEventId(), "1", Duration.ofHours(24));
        if (!Boolean.TRUE.equals(first)) {
            log.warn("重复事件已消费，跳过: {}", event.getEventId());
            return;
        }
        Map<String, Object> p = event.getPayload();
        switch (event.getType()) {
            case "REGISTRATION_EVENT" -> {
                // payload 经 JSON 反序列化后数字是 Integer，统一用 event.getLong() 走 Number.longValue()
                Long userId = event.getLong("userId");
                notifyService.send(userId, "报名成功",
                        "您已成功报名活动《" + p.get("activityTitle") + "》，请准时参加",
                        "ACTIVITY_REMIND", event.getLong("activityId"));
            }
            case "CLUB_APPROVED_EVENT" -> {
                Long leaderId = event.getLong("leaderId");
                String result = (String) p.get("result");
                String reason = p.get("reason") == null ? "" : p.get("reason").toString();
                notifyService.send(leaderId, "社团审批结果",
                        "您的社团《" + p.get("clubName") + "》已" + ("APPROVED".equals(result) ? "通过审批" : "被驳回" + reason),
                        "CLUB_APPROVAL", event.getLong("clubId"));
            }
            case "CLUB_JOIN_EVENT" -> {
                Long userId = event.getLong("userId");
                String result = (String) p.get("result");
                notifyService.send(userId, "入社申请结果",
                        "您申请加入的社团《" + p.get("clubName") + "》" + ("APPROVED".equals(result) ? "已通过，欢迎加入" : "未通过，可完善申请理由后再次申请"),
                        "CLUB_JOIN", event.getLong("clubId"));
            }
            case "TEAM_JOIN_EVENT" -> {
                Long leaderId = event.getLong("leaderId");
                notifyService.send(leaderId, "组队新成员",
                        "队员 " + p.get("memberName") + " 加入了您的队伍《" + p.get("teamName") + "》",
                        "TEAM", event.getLong("teamId"));
            }
            case "TRADE_EVENT" -> {
                notifyService.send(event.getLong("sellerId"), "二手成交",
                        "您发布的《" + p.get("title") + "》已成交", "TRADE", event.getLong("itemId"));
                if (p.get("buyerId") != null) {
                    notifyService.send(event.getLong("buyerId"), "交易成功",
                            "您购买的《" + p.get("title") + "》已确认成交，请与卖家联系", "TRADE", event.getLong("itemId"));
                }
            }
            case "SECONDHAND_RESERVED_EVENT" -> {
                notifyService.send(event.getLong("sellerId"), "商品被预约",
                        "您发布的《" + p.get("title") + "》有同学预约了，请及时确认成交",
                        "SECONDHAND", event.getLong("itemId"));
            }
            case "LOSTFOUND_CLAIM_EVENT" -> {
                notifyService.send(event.getLong("publisherId"), "失物招领新进展",
                        "您发布的《" + p.get("title") + "》已有人认领，请核实后结案",
                        "LOST_FOUND", event.getLong("lostFoundId"));
            }
            default -> log.warn("未知事件类型: {}", event.getType());
        }
    }
}