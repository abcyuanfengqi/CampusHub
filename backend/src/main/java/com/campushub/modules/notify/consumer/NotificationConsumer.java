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
        if (event == null || event.getEventId() == null) {
            log.warn("收到空事件或缺少 eventId，已忽略");
            return;
        }
        String idempotentKey = IDEMPOTENT_KEY_PREFIX + event.getEventId();
        // 幂等校验：同一 eventId 24 小时内只消费一次
        Boolean first = redisTemplate.opsForValue()
                .setIfAbsent(idempotentKey, "1", Duration.ofHours(24));
        if (!Boolean.TRUE.equals(first)) {
            log.warn("重复事件已消费，跳过: {}", event.getEventId());
            return;
        }
        Map<String, Object> p = event.getPayload();
        try {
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
                    String result = (String) p.get("result");
                    Long clubId = event.getLong("clubId");
                    if ("PENDING".equals(result)) {
                        // 新申请：通知社长去审批
                        notifyService.send(event.getLong("leaderId"), "入社申请",
                                "同学 " + p.get("applicantName") + " 申请加入社团《" + p.get("clubName") + "》，请及时审批",
                                "CLUB_JOIN", clubId);
                    } else {
                        // 审批结果：通知申请人
                        Long userId = event.getLong("userId");
                        notifyService.send(userId, "入社申请结果",
                                "您申请加入的社团《" + p.get("clubName") + "》" + ("APPROVED".equals(result) ? "已通过，欢迎加入" : "未通过，可完善申请理由后再次申请"),
                                "CLUB_JOIN", clubId);
                    }
                }
                case "TEAM_JOIN_EVENT" -> {
                    String result = p.get("result") == null ? "PENDING" : p.get("result").toString();
                    // refId 优先用 competitionId，前端可直接跳到竞赛详情页处理/查看队伍
                    Long refId = event.getLong("competitionId") != null ? event.getLong("competitionId") : event.getLong("teamId");
                    if ("APPROVED".equals(result)) {
                        notifyService.send(event.getLong("userId"), "入队申请已通过",
                                "您申请加入的队伍《" + p.get("teamName") + "》已通过审批，欢迎加入",
                                "TEAM", refId);
                    } else if ("REJECTED".equals(result)) {
                        notifyService.send(event.getLong("userId"), "入队申请未通过",
                                "您申请加入的队伍《" + p.get("teamName") + "》未通过审批，可尝试申请其他队伍",
                                "TEAM", refId);
                    } else {
                        notifyService.send(event.getLong("leaderId"), "组队新申请",
                                "队员 " + p.get("memberName") + " 申请加入您的队伍《" + p.get("teamName") + "》，请及时审批",
                                "TEAM", refId);
                    }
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
        } catch (RuntimeException e) {
            // 处理失败：释放幂等键，让 MQ 重试时能够重新消费（否则重试会被当成"重复事件"直接丢弃）
            try {
                redisTemplate.delete(idempotentKey);
            } catch (Exception ignored) {
                // 释放失败时依赖 24h TTL 自动过期
            }
            log.error("事件处理失败，已释放幂等键等待重试: eventId={}, error={}", event.getEventId(), e.getMessage());
            throw e;
        }
    }
}