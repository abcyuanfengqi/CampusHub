package com.campushub.modules.activity.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campushub.common.event.EventPublisher;
import com.campushub.common.exception.BusinessException;
import com.campushub.common.result.ResultCode;
import com.campushub.common.utils.UserContext;
import com.campushub.modules.activity.entity.Activity;
import com.campushub.modules.activity.entity.ActivityCheckin;
import com.campushub.modules.activity.entity.ActivityRegistration;
import com.campushub.modules.activity.mapper.ActivityCheckinMapper;
import com.campushub.modules.activity.mapper.ActivityMapper;
import com.campushub.modules.activity.mapper.ActivityRegistrationMapper;
import com.campushub.modules.activity.service.ActivityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 活动组织服务（M4）
 * 状态机 + Redis原子计数（R7）+ 动态签到码 + 异步消息（ADR-006）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ActivityServiceImpl implements ActivityService {

    private final ActivityMapper activityMapper;
    private final ActivityRegistrationMapper registrationMapper;
    private final ActivityCheckinMapper checkinMapper;
    private final StringRedisTemplate redisTemplate;
    private final EventPublisher eventPublisher;

    private static final String COUNT_KEY_PREFIX = "activity:count:";
    private static final String CHECKIN_CODE_PREFIX = "activity:checkin:code:";
    private static final Duration CHECKIN_CODE_TTL = Duration.ofMinutes(10);
    private static final SecureRandom RANDOM = new SecureRandom();

    /** 仅活动组织者或管理员可操作活动状态 */
    private void requireOrganizerOrAdmin(Activity a) {
        if (!UserContext.isAdmin() && !a.getOrganizerId().equals(UserContext.getUserId())) {
            throw new BusinessException("仅活动组织者或管理员可执行该操作");
        }
    }

    /** 活动时间与人数合法性校验 */
    private void validateActivity(Activity a) {
        if (a.getTitle() != null) {
            if (!StringUtils.hasText(a.getTitle())) {
                throw new BusinessException("活动标题不能为空");
            }
            if (a.getTitle().trim().length() > 60) {
                throw new BusinessException("活动标题不能超过 60 个字符");
            }
        }
        if (a.getStartTime() != null && a.getEndTime() != null && !a.getEndTime().isAfter(a.getStartTime())) {
            throw new BusinessException("活动结束时间必须晚于开始时间");
        }
        if (a.getMaxParticipants() != null && a.getMaxParticipants() <= 0) {
            throw new BusinessException("最大参与人数必须大于 0");
        }
    }

    @Override
    public Activity createActivity(Activity activity) {
        if (!UserContext.isAdmin() && !UserContext.isLeader()) {
            throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "仅管理员或社团社长可创建活动");
        }
        if (!StringUtils.hasText(activity.getTitle())) {
            throw new BusinessException("活动标题不能为空");
        }
        validateActivity(activity);
        activity.setId(null);            // 防止前端传入 id 覆盖已有记录
        activity.setOrganizerId(UserContext.getUserId());
        activity.setStatus("DRAFT");
        activity.setCurrentParticipants(0);
        activity.setCreateTime(LocalDateTime.now());
        activityMapper.insert(activity);
        return activity;
    }

    @Override
    @Transactional
    public Activity publish(Long id) {
        Activity a = getActivity(id);
        requireOrganizerOrAdmin(a);
        if (!"DRAFT".equals(a.getStatus())) {
            throw new BusinessException("仅草稿状态可发布");
        }
        a.setStatus("PUBLISHED");
        activityMapper.updateById(a);
        return a;
    }

    @Override
    @Transactional
    public Activity openRegister(Long id) {
        Activity a = getActivity(id);
        requireOrganizerOrAdmin(a);
        if (!"PUBLISHED".equals(a.getStatus()) && !"REGISTERING".equals(a.getStatus())) {
            throw new BusinessException("仅已发布状态可开放报名");
        }
        a.setStatus("REGISTERING");
        // 初始化 Redis 计数（以DB为准，幂等覆盖）
        redisTemplate.opsForValue().set(COUNT_KEY_PREFIX + id,
                String.valueOf(a.getCurrentParticipants() == null ? 0 : a.getCurrentParticipants()));
        activityMapper.updateById(a);
        return a;
    }

    @Override
    @Transactional
    public Activity cancel(Long id) {
        Activity a = getActivity(id);
        requireOrganizerOrAdmin(a);
        if ("FINISHED".equals(a.getStatus()) || "CANCELLED".equals(a.getStatus())) {
            throw new BusinessException("活动已结束或已取消，不可重复操作");
        }
        a.setStatus("CANCELLED");
        activityMapper.updateById(a);
        // 清理 Redis 中的报名计数与签到码，避免取消后仍可凭旧签到码核销
        try {
            redisTemplate.delete(COUNT_KEY_PREFIX + id);
            redisTemplate.delete(CHECKIN_CODE_PREFIX + id);
        } catch (Exception e) {
            log.warn("取消活动时清理 Redis 缓存失败: activityId={}, error={}", id, e.getMessage());
        }
        return a;
    }

    @Override
    @Transactional
    public Activity finish(Long id) {
        Activity a = getActivity(id);
        requireOrganizerOrAdmin(a);
        if (!"IN_PROGRESS".equals(a.getStatus()) && !"REGISTERING".equals(a.getStatus())) {
            throw new BusinessException("仅报名中或进行中可结束");
        }
        a.setStatus("FINISHED");
        activityMapper.updateById(a);
        return a;
    }

    @Override
    @Transactional
    public Activity updateActivity(Activity activity) {
        Activity exist = getActivity(activity.getId());
        requireOrganizerOrAdmin(exist);
        if ("CANCELLED".equals(exist.getStatus()) || "FINISHED".equals(exist.getStatus())) {
            throw new BusinessException("活动已结束或已取消，不可编辑");
        }
        validateActivity(activity);
        // 状态只允许通过状态机接口流转，编辑接口不能直接篡改
        activity.setStatus(null);
        activity.setCurrentParticipants(null);
        activity.setOrganizerId(null);
        activity.setCreateTime(null);
        activityMapper.updateById(activity);
        return getActivity(activity.getId());
    }

    @Override
    public Page<Activity> pageActivities(int page, int size, String keyword, String status) {
        LambdaQueryWrapper<Activity> qw = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            qw.like(Activity::getTitle, keyword);
        }
        if (StringUtils.hasText(status)) {
            if ("DRAFT".equals(status) && !UserContext.isAdmin()) {
                // 草稿属于未公开内容：普通用户只能查看自己发布的草稿
                qw.eq(Activity::getOrganizerId, UserContext.getUserId());
            }
            qw.eq(Activity::getStatus, status);
        } else {
            // 列表默认不展示草稿（组织者可在"我的活动"中查看）
            qw.ne(Activity::getStatus, "DRAFT");
        }
        qw.orderByDesc(Activity::getCreateTime);
        return activityMapper.selectPage(new Page<>(page, size), qw);
    }

    @Override
    public Activity getActivity(Long id) {
        Activity a = activityMapper.selectById(id);
        if (a == null) {
            throw new BusinessException("活动不存在");
        }
        // 草稿仅组织者本人和管理员可见
        if ("DRAFT".equals(a.getStatus())
                && !UserContext.isAdmin()
                && !a.getOrganizerId().equals(UserContext.getUserIdOrNull())) {
            throw new BusinessException("活动不存在或尚未发布");
        }
        return a;
    }

    @Override
    @Transactional
    public Map<String, Object> register(Long activityId) {
        Activity a = getActivity(activityId);
        // 1. 状态机校验：仅 REGISTERING 可报名
        if (!"REGISTERING".equals(a.getStatus())) {
            throw new BusinessException("活动当前不可报名（状态: " + a.getStatus() + "）");
        }
        Long userId = UserContext.getUserId();
        if (Objects.equals(a.getOrganizerId(), userId)) {
            throw new BusinessException("活动组织者无需报名");
        }
        // 2. 一人一报：已取消的报名允许重新报名（复用原记录，避免唯一键冲突）
        ActivityRegistration exist = registrationMapper.selectOne(
                new LambdaQueryWrapper<ActivityRegistration>()
                        .eq(ActivityRegistration::getActivityId, activityId)
                        .eq(ActivityRegistration::getUserId, userId));
        if (exist != null && !"CANCELLED".equals(exist.getStatus())) {
            throw new BusinessException("您已报名该活动");
        }
        // 3. Redis 原子扣减名额（防超卖，R7）
        //    若 key 不存在（Redis 重启 / SQL 直接导入的活动），先按 DB 真实人数初始化，避免 INCR 从 1 覆盖真实人数
        String countKey = COUNT_KEY_PREFIX + activityId;
        if (Boolean.FALSE.equals(redisTemplate.hasKey(countKey))) {
            int dbCount = a.getCurrentParticipants() == null ? 0 : a.getCurrentParticipants();
            redisTemplate.opsForValue().setIfAbsent(countKey, String.valueOf(dbCount));
        }
        Long current = redisTemplate.opsForValue().increment(countKey);

        // 3.1 关键补偿：Redis 不参与数据库事务，回滚时必须归还名额
        boolean txActive = TransactionSynchronizationManager.isSynchronizationActive();
        if (txActive) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        redisTemplate.opsForValue().decrement(countKey);
                        log.warn("报名事务回滚，已归还名额: activityId={}", activityId);
                    }
                }
            });
        }

        if (a.getMaxParticipants() != null && a.getMaxParticipants() <= 0) {
            if (!txActive) {
                redisTemplate.opsForValue().decrement(countKey);
            }
            throw new BusinessException("名额已满");
        }
        if (a.getMaxParticipants() != null && current != null && current > a.getMaxParticipants()) {
            if (!txActive) {
                redisTemplate.opsForValue().decrement(countKey);
            }
            throw new BusinessException("名额已满");
        }
        // 4. 回写 DB 当前人数（以 Redis 计数为准）
        activityMapper.update(null,
                new UpdateWrapper<Activity>()
                        .eq("id", activityId)
                        .set("current_participants", current));
        // 5. 写报名记录（并发双击时由唯一键 uk_activity_user 兜底，转为友好提示）
        try {
            if (exist == null) {
                ActivityRegistration reg = new ActivityRegistration();
                reg.setActivityId(activityId);
                reg.setUserId(userId);
                reg.setStatus("REGISTERED");
                reg.setRegisterTime(LocalDateTime.now());
                registrationMapper.insert(reg);
            } else {
                exist.setStatus("REGISTERED");
                exist.setRegisterTime(LocalDateTime.now());
                exist.setCheckInTime(null);
                registrationMapper.updateById(exist);
            }
        } catch (DuplicateKeyException e) {
            if (!txActive) {
                redisTemplate.opsForValue().decrement(countKey);
            }
            throw new BusinessException("您已报名该活动，请勿重复提交");
        }
        // 6. 异步发布事件（通知，L7时序图）
        Map<String, Object> payload = new HashMap<>();
        payload.put("activityId", activityId);
        payload.put("activityTitle", a.getTitle());
        payload.put("userId", userId);
        eventPublisher.publish("REGISTRATION_EVENT", userId, payload);

        Map<String, Object> result = new HashMap<>();
        result.put("activityId", activityId);
        result.put("status", "REGISTERED");
        return result;
    }

    @Override
    @Transactional
    public void cancelRegistration(Long activityId) {
        Activity a = getActivity(activityId);
        if (!"REGISTERING".equals(a.getStatus())) {
            throw new BusinessException("活动当前不在报名阶段，不能取消报名");
        }
        Long userId = UserContext.getUserId();
        ActivityRegistration reg = registrationMapper.selectOne(
                new LambdaQueryWrapper<ActivityRegistration>()
                        .eq(ActivityRegistration::getActivityId, activityId)
                        .eq(ActivityRegistration::getUserId, userId));
        if (reg == null) {
            throw new BusinessException("未找到有效报名记录");
        }
        if ("CHECKED_IN".equals(reg.getStatus())) {
            throw new BusinessException("已签到的报名不能取消");
        }
        if (!"REGISTERED".equals(reg.getStatus())) {
            throw new BusinessException("未找到有效报名记录");
        }
        reg.setStatus("CANCELLED");
        registrationMapper.updateById(reg);
        // 名额归还：MySQL 与 Redis 双端都减（修复此前只减 Redis、DB 人数不减的 Bug）
        activityMapper.update(null,
                new UpdateWrapper<Activity>().eq("id", activityId).gt("current_participants", 0)
                        .setSql("current_participants = current_participants - 1"));
        String countKey = COUNT_KEY_PREFIX + activityId;
        Long after = redisTemplate.opsForValue().decrement(countKey);
        if (after != null && after < 0) {
            redisTemplate.opsForValue().set(countKey, "0");
        }
    }

    @Override
    public Map<String, Object> generateCheckinCode(Long activityId) {
        Activity a = getActivity(activityId);
        requireOrganizerOrAdmin(a);
        if (!"REGISTERING".equals(a.getStatus()) && !"IN_PROGRESS".equals(a.getStatus())) {
            throw new BusinessException("活动未开始或已结束，不能生成签到码");
        }
        String code = String.format("%06d", RANDOM.nextInt(1000000));
        redisTemplate.opsForValue().set(CHECKIN_CODE_PREFIX + activityId, code, CHECKIN_CODE_TTL);
        Map<String, Object> result = new HashMap<>();
        result.put("activityId", activityId);
        result.put("code", code);
        result.put("expiresIn", CHECKIN_CODE_TTL.getSeconds());
        return result;
    }

    @Override
    @Transactional
    public Map<String, Object> checkIn(Long activityId, String code) {
        Activity a = getActivity(activityId);
        if (!"IN_PROGRESS".equals(a.getStatus()) && !"REGISTERING".equals(a.getStatus())) {
            throw new BusinessException("活动未在进行中，不能签到");
        }
        Long userId = UserContext.getUserId();
        // 必须已报名（已签到用户的报名状态为 CHECKED_IN，也属于已报名）
        Long regCount = registrationMapper.selectCount(
                new LambdaQueryWrapper<ActivityRegistration>()
                        .eq(ActivityRegistration::getActivityId, activityId)
                        .eq(ActivityRegistration::getUserId, userId)
                        .in(ActivityRegistration::getStatus, "REGISTERED", "CHECKED_IN"));
        if (regCount == 0) {
            throw new BusinessException("未报名该活动，不能签到");
        }
        // 一人一次（唯一键）
        Long ckCount = checkinMapper.selectCount(
                new LambdaQueryWrapper<ActivityCheckin>()
                        .eq(ActivityCheckin::getActivityId, activityId)
                        .eq(ActivityCheckin::getUserId, userId));
        if (ckCount > 0) {
            throw new BusinessException("已签到，请勿重复");
        }
        // 真实签到码校验：必须与组织者生成的 6 位动态码一致且未过期
        String cached = redisTemplate.opsForValue().get(CHECKIN_CODE_PREFIX + activityId);
        if (!StringUtils.hasText(cached)) {
            throw new BusinessException("签到码未生成或已过期，请联系活动组织者");
        }
        if (!StringUtils.hasText(code) || !cached.equals(code.trim())) {
            throw new BusinessException("签到码错误");
        }
        ActivityCheckin ck = new ActivityCheckin();
        ck.setActivityId(activityId);
        ck.setUserId(userId);
        ck.setCheckinTime(LocalDateTime.now());
        ck.setCheckinMethod("QR_CODE");
        try {
            checkinMapper.insert(ck);
        } catch (DuplicateKeyException e) {
            // 并发重复提交：唯一键 uk_activity_user 兜底
            throw new BusinessException("已签到，请勿重复");
        }
        // 更新报名状态为 CHECKED_IN
        registrationMapper.update(null,
                new UpdateWrapper<ActivityRegistration>()
                        .eq("activity_id", activityId)
                        .eq("user_id", userId)
                        .set("status", "CHECKED_IN")
                        .set("check_in_time", LocalDateTime.now()));
        Map<String, Object> result = new HashMap<>();
        result.put("checkinId", ck.getId());
        result.put("activityId", activityId);
        result.put("status", "CHECKED_IN");
        result.put("checkinTime", ck.getCheckinTime());
        return result;
    }

    @Override
    @Transactional
    public Map<String, Object> manualCheckin(Long activityId, Long userId) {
        Activity a = getActivity(activityId);
        requireOrganizerOrAdmin(a);
        if (!"IN_PROGRESS".equals(a.getStatus()) && !"REGISTERING".equals(a.getStatus())) {
            throw new BusinessException("活动未开始或已结束，不能签到");
        }
        ActivityRegistration reg = registrationMapper.selectOne(
                new LambdaQueryWrapper<ActivityRegistration>()
                        .eq(ActivityRegistration::getActivityId, activityId)
                        .eq(ActivityRegistration::getUserId, userId));
        if (reg == null || !("REGISTERED".equals(reg.getStatus()) || "CHECKED_IN".equals(reg.getStatus()))) {
            throw new BusinessException("该用户未报名该活动");
        }
        if ("CHECKED_IN".equals(reg.getStatus())) {
            throw new BusinessException("该用户已签到");
        }
        ActivityCheckin exist = checkinMapper.selectOne(
                new LambdaQueryWrapper<ActivityCheckin>()
                        .eq(ActivityCheckin::getActivityId, activityId)
                        .eq(ActivityCheckin::getUserId, userId));
        if (exist == null) {
            exist = new ActivityCheckin();
            exist.setActivityId(activityId);
            exist.setUserId(userId);
            exist.setCheckinTime(LocalDateTime.now());
            exist.setCheckinMethod("MANUAL");
            checkinMapper.insert(exist);
        }
        registrationMapper.update(null,
                new UpdateWrapper<ActivityRegistration>()
                        .eq("activity_id", activityId)
                        .eq("user_id", userId)
                        .set("status", "CHECKED_IN")
                        .set("check_in_time", LocalDateTime.now()));
        Map<String, Object> result = new HashMap<>();
        result.put("checkinId", exist.getId());
        result.put("activityId", activityId);
        result.put("userId", userId);
        result.put("status", "CHECKED_IN");
        result.put("checkinMethod", "MANUAL");
        result.put("checkinTime", exist.getCheckinTime());
        return result;
    }

    @Override
    public List<Map<String, Object>> registrations(Long activityId) {
        Activity a = getActivity(activityId);
        requireOrganizerOrAdmin(a);
        return registrationMapper.selectRegistrationsByActivity(activityId);
    }

    @Override
    public List<ActivityRegistration> myRegistrations(Long userId) {
        return registrationMapper.selectList(
                new LambdaQueryWrapper<ActivityRegistration>()
                        .eq(ActivityRegistration::getUserId, userId)
                        .orderByDesc(ActivityRegistration::getRegisterTime));
    }

    @Override
    public List<Activity> myActivities(Long userId) {
        return activityMapper.selectList(
                new LambdaQueryWrapper<Activity>()
                        .eq(Activity::getOrganizerId, userId)
                        .orderByDesc(Activity::getCreateTime));
    }

    @Override
    @Transactional
    public void updateStatusByTime() {
        LocalDateTime now = LocalDateTime.now();
        // 批量、带条件的状态推进（只动真正需要流转的行）
        int started = activityMapper.update(null,
                new UpdateWrapper<Activity>()
                        .eq("status", "REGISTERING")
                        .isNotNull("start_time")
                        .le("start_time", now)
                        .set("status", "IN_PROGRESS"));

        int finished = activityMapper.update(null,
                new UpdateWrapper<Activity>()
                        .eq("status", "IN_PROGRESS")
                        .isNotNull("end_time")
                        .lt("end_time", now)
                        .set("status", "FINISHED"));

        if (started + finished > 0) {
            log.info("活动状态自动流转：开始 {} 条，结束 {} 条", started, finished);
        }
    }
}