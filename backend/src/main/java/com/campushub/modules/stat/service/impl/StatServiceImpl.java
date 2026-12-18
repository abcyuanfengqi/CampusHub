package com.campushub.modules.stat.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campushub.modules.stat.entity.StatDaily;
import com.campushub.modules.stat.mapper.StatDailyMapper;
import com.campushub.modules.stat.mapper.StatMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 数据看板服务（M9）
 * 实时聚合（StatMapper 单模块 SQL）+ stat_daily 每日快照 + Redis 缓存（60s）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StatServiceImpl {

    private static final String CACHE_PREFIX = "stat:dashboard:";
    private static final Duration CACHE_TTL = Duration.ofSeconds(60);

    private final StatDailyMapper statDailyMapper;
    private final StatMapper statMapper;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    /** 生成某日统计（定时任务调用，uk_date 幂等） */
    @Transactional
    public void generateDailyStat(LocalDate date) {
        LocalDate next = date.plusDays(1);
        LocalDateTime start = date.atStartOfDay();
        LocalDateTime end = next.atStartOfDay();

        StatDaily sd = new StatDaily();
        sd.setStatDate(date);
        sd.setNewUsers((int) statMapper.countNewUsers(start, end));
        sd.setNewActivities((int) statMapper.countNewActivities(start, end));
        sd.setNewSecondhand((int) statMapper.countNewSecondhand(start, end));
        sd.setNewClubs((int) statMapper.countNewClubs(start, end));
        sd.setActiveUsers((int) statMapper.countActiveUsers(start, end));

        // 幂等：存在则更新，不存在插入
        StatDaily exist = statDailyMapper.selectOne(
                new LambdaQueryWrapper<StatDaily>().eq(StatDaily::getStatDate, date));
        if (exist != null) {
            sd.setId(exist.getId());
            statDailyMapper.updateById(sd);
        } else {
            statDailyMapper.insert(sd);
        }
    }

    /** 看板聚合数据（带 60 秒 Redis 缓存） */
    public Map<String, Object> dashboard(int days) {
        int n = Math.min(Math.max(days, 7), 90);
        String cacheKey = CACHE_PREFIX + n;
        try {
            String cached = redisTemplate.opsForValue().get(cacheKey);
            if (cached != null) {
                return objectMapper.readValue(cached, new TypeReference<Map<String, Object>>() {});
            }
        } catch (Exception e) {
            log.warn("读取看板缓存失败，回退直查数据库: {}", e.getMessage());
        }

        Map<String, Object> result = new HashMap<>();

        // 趋势：最近 n 天（先按日期倒序取 LIMIT n，再反转成正序给图表）
        List<StatDaily> stats = statDailyMapper.selectList(
                new LambdaQueryWrapper<StatDaily>()
                        .orderByDesc(StatDaily::getStatDate)
                        .last("LIMIT " + n));
        Collections.reverse(stats);
        List<Map<String, Object>> trend = new ArrayList<>();
        for (StatDaily s : stats) {
            Map<String, Object> p = new HashMap<>();
            p.put("date", s.getStatDate().toString());
            p.put("newUsers", s.getNewUsers());
            p.put("activeUsers", s.getActiveUsers());
            p.put("newActivities", s.getNewActivities());
            p.put("newClubs", s.getNewClubs());
            p.put("newSecondhand", s.getNewSecondhand());
            trend.add(p);
        }

        Map<String, Object> userStats = new HashMap<>();
        userStats.put("total", statMapper.countUsers());
        userStats.put("trend", trend);
        result.put("userStats", userStats);
        result.put("trend", trend);

        result.put("clubTotal", statMapper.countClubs());
        result.put("activityTotal", statMapper.countActivities());
        result.put("secondhandTotal", statMapper.countSecondhand());
        result.put("lostfoundTotal", statMapper.countLostFound());
        result.put("secondhandSold", statMapper.countSecondhandSold());
        result.put("lostfoundResolved", statMapper.countLostFoundResolved());
        result.put("pendingClubs", statMapper.countPendingClubs());
        result.put("registeringActivities", statMapper.countRegisteringActivities());
        result.put("clubCategory", statMapper.clubCategory());
        result.put("activityStatus", statMapper.activityStatus());
        result.put("topClubs", statMapper.topClubs());

        // ===== 2026-12-18 功能补齐：日活、热门活动、活动参与率、二手分类 =====
        LocalDate today = LocalDate.now();
        long activeToday = statMapper.countActiveUsers(today.atStartOfDay(), today.plusDays(1).atStartOfDay());
        userStats.put("activeUsers", activeToday);
        result.put("activeUsers", activeToday);
        Map<String, Object> part = statMapper.activityParticipation();
        Object joinedObj = part == null ? null : (part.get("joined") != null ? part.get("joined") : part.get("JOINED"));
        Object capObj = part == null ? null : (part.get("capacity") != null ? part.get("capacity") : part.get("CAPACITY"));
        long joinedCnt = joinedObj == null ? 0 : ((Number) joinedObj).longValue();
        long capCnt = capObj == null ? 0 : ((Number) capObj).longValue();
        result.put("activityParticipationRate", capCnt > 0 ? Math.round(joinedCnt * 1000.0 / capCnt) / 10.0 : 0.0);
        result.put("topActivities", statMapper.topActivities());
        result.put("secondhandCategory", statMapper.secondhandCategory());

        try {
            String json = objectMapper.writeValueAsString(result);
            redisTemplate.opsForValue().set(cacheKey, json, CACHE_TTL);
        } catch (Exception e) {
            log.warn("写入看板缓存失败: {}", e.getMessage());
        }
        return result;
    }
}