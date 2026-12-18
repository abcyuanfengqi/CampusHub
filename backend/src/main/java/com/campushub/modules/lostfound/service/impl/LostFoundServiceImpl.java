package com.campushub.modules.lostfound.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campushub.common.event.EventPublisher;
import com.campushub.common.exception.BusinessException;
import com.campushub.common.utils.UserContext;
import com.campushub.modules.lostfound.entity.LostFound;
import com.campushub.modules.lostfound.mapper.LostFoundMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 失物招领服务（M7）
 * 状态机: PENDING → CLAIMED → RESOLVED；PENDING → RESOLVED
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LostFoundServiceImpl {

    private final LostFoundMapper lostFoundMapper;
    private final EventPublisher eventPublisher;

    public LostFound publish(LostFound lf) {
        if (!StringUtils.hasText(lf.getTitle())) {
            throw new BusinessException("物品名称不能为空");
        }
        if (lf.getTitle().trim().length() > 50) {
            throw new BusinessException("物品名称不能超过 50 个字符");
        }
        if (!"LOST".equals(lf.getType()) && !"FOUND".equals(lf.getType())) {
            throw new BusinessException("类型只能是 LOST 或 FOUND");
        }
        if (lf.getDescription() != null && lf.getDescription().length() > 1000) {
            throw new BusinessException("描述不能超过 1000 字");
        }
        if (lf.getContact() != null && lf.getContact().trim().length() > 100) {
            throw new BusinessException("联系方式不能超过 100 个字符");
        }
        lf.setId(null);                  // 防止前端传入 id 覆盖已有记录
        lf.setPublisherId(UserContext.getUserId());
        lf.setFinderId(null);
        lf.setStatus("PENDING");
        lf.setCreateTime(LocalDateTime.now());
        lf.setUpdateTime(LocalDateTime.now());
        lostFoundMapper.insert(lf);
        return lf;
    }

    public LostFound update(LostFound lf) {
        if (lf.getId() == null) {
            throw new BusinessException("缺少记录ID");
        }
        if (lf.getTitle() != null && (!StringUtils.hasText(lf.getTitle()) || lf.getTitle().trim().length() > 50)) {
            throw new BusinessException("物品名称不能为空且不超过 50 个字符");
        }
        if (lf.getType() != null && !"LOST".equals(lf.getType()) && !"FOUND".equals(lf.getType())) {
            throw new BusinessException("类型只能是 LOST 或 FOUND");
        }
        if (lf.getDescription() != null && lf.getDescription().length() > 1000) {
            throw new BusinessException("描述不能超过 1000 字");
        }
        LostFound exist = get(lf.getId());
        if (!UserContext.isAdmin() && !exist.getPublisherId().equals(UserContext.getUserId())) {
            throw new BusinessException("仅发布人可编辑");
        }
        if (!"PENDING".equals(exist.getStatus())) {
            throw new BusinessException("已处理记录不可编辑");
        }
        lf.setPublisherId(null);
        lf.setStatus(null);
        lf.setFinderId(null);
        lf.setCreateTime(null);
        lf.setUpdateTime(LocalDateTime.now());
        lostFoundMapper.updateById(lf);
        return get(lf.getId());
    }

    public Page<LostFound> page(int page, int size, String type, String keyword, String location) {
        LambdaQueryWrapper<LostFound> qw = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(type)) {
            qw.eq(LostFound::getType, type);
        }
        if (StringUtils.hasText(keyword)) {
            qw.like(LostFound::getTitle, keyword);
        }
        if (StringUtils.hasText(location)) {
            qw.like(LostFound::getLocation, location);
        }
        qw.orderByDesc(LostFound::getCreateTime);
        return lostFoundMapper.selectPage(new Page<>(page, size), qw);
    }

    public LostFound get(Long id) {
        LostFound lf = lostFoundMapper.selectById(id);
        if (lf == null) {
            throw new BusinessException("记录不存在");
        }
        return lf;
    }

    /** 认领（PENDING→CLAIMED，记录认领人并异步通知发布者） */
    @Transactional
    public LostFound claim(Long id) {
        LostFound lf = get(id);
        if (!"PENDING".equals(lf.getStatus())) {
            throw new BusinessException("该记录已处理");
        }
        Long userId = UserContext.getUserId();
        if (lf.getPublisherId().equals(userId)) {
            throw new BusinessException("不能认领自己发布的记录");
        }
        lf.setStatus("CLAIMED");
        lf.setFinderId(userId);
        lf.setUpdateTime(LocalDateTime.now());
        lostFoundMapper.updateById(lf);

        Map<String, Object> payload = new HashMap<>();
        payload.put("lostFoundId", id);
        payload.put("title", lf.getTitle());
        payload.put("publisherId", lf.getPublisherId());
        payload.put("claimerId", userId);
        eventPublisher.publish("LOSTFOUND_CLAIM_EVENT", lf.getPublisherId(), payload);
        return lf;
    }

    /** 驳回认领（仅发布人或管理员；CLAIMED → PENDING，释放认领人等待其他同学认领） */
    @Transactional
    public LostFound rejectClaim(Long id) {
        LostFound lf = get(id);
        if (!UserContext.isAdmin() && !lf.getPublisherId().equals(UserContext.getUserId())) {
            throw new BusinessException("仅发布人或管理员可驳回认领");
        }
        if (!"CLAIMED".equals(lf.getStatus())) {
            throw new BusinessException("当前状态没有待审核的认领申请");
        }
        lostFoundMapper.update(null,
                new UpdateWrapper<LostFound>()
                        .eq("id", id)
                        .set("status", "PENDING")
                        .set("finder_id", null)
                        .set("update_time", LocalDateTime.now()));
        return get(id);
    }

    /** 核实结案（仅发布人或管理员） */
    @Transactional
    public LostFound resolve(Long id) {
        LostFound lf = get(id);
        if (!UserContext.isAdmin() && !lf.getPublisherId().equals(UserContext.getUserId())) {
            throw new BusinessException("仅发布人或管理员可结案");
        }
        if (!"PENDING".equals(lf.getStatus()) && !"CLAIMED".equals(lf.getStatus())) {
            throw new BusinessException("当前状态不可结案");
        }
        lf.setStatus("RESOLVED");
        lf.setUpdateTime(LocalDateTime.now());
        lostFoundMapper.updateById(lf);
        return lf;
    }

    /**
     * 超期 30 天自动归档关闭（定时任务调用）：仍处于 PENDING/CLAIMED 且发布超过 30 天的记录自动结案
     */
    public int archiveExpired() {
        LocalDateTime deadline = LocalDateTime.now().minusDays(30);
        return lostFoundMapper.update(null,
                new UpdateWrapper<LostFound>()
                        .in("status", "PENDING", "CLAIMED")
                        .lt("create_time", deadline)
                        .set("status", "RESOLVED")
                        .set("update_time", LocalDateTime.now()));
    }

    public Page<LostFound> mine(Long userId, int page, int size) {
        return lostFoundMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<LostFound>()
                        .eq(LostFound::getPublisherId, userId)
                        .orderByDesc(LostFound::getCreateTime));
    }
}