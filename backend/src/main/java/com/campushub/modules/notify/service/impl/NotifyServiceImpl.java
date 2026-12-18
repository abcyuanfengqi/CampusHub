package com.campushub.modules.notify.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campushub.common.exception.BusinessException;
import com.campushub.modules.notify.entity.Announcement;
import com.campushub.modules.notify.entity.Notification;
import com.campushub.modules.notify.mapper.AnnouncementMapper;
import com.campushub.modules.notify.mapper.NotificationMapper;
import com.campushub.modules.notify.service.NotifyService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class NotifyServiceImpl implements NotifyService {

    private final NotificationMapper notificationMapper;
    private final AnnouncementMapper announcementMapper;

    @Override
    @Transactional
    public void send(Long userId, String title, String content, String type, Long refId) {
        Notification n = new Notification();
        n.setUserId(userId);
        n.setTitle(title);
        n.setContent(content);
        n.setType(type);
        n.setRefId(refId);
        n.setIsRead(0);
        n.setCreateTime(LocalDateTime.now());
        notificationMapper.insert(n);
    }

    @Override
    @Transactional
    public void sendToUserList(List<Long> userIds, String title, String content, String type, Long refId) {
        for (Long userId : userIds) {
            send(userId, title, content, type, refId);
        }
    }

    @Override
    public Page<Notification> pageMine(Long userId, int page, int size, String type, Integer isRead) {
        return notificationMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<Notification>()
                        .eq(Notification::getUserId, userId)
                        .eq(StringUtils.hasText(type), Notification::getType, type)
                        .eq(isRead != null, Notification::getIsRead, isRead)
                        .orderByDesc(Notification::getCreateTime));
    }

    @Override
    public long countUnread(Long userId) {
        return notificationMapper.selectCount(
                new LambdaQueryWrapper<Notification>()
                        .eq(Notification::getUserId, userId)
                        .eq(Notification::getIsRead, 0));
    }

    @Override
    @Transactional
    public void markRead(Long notificationId, Long userId) {
        notificationMapper.update(null,
                new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<Notification>()
                        .eq("id", notificationId)
                        .eq("user_id", userId)
                        .set("is_read", 1));
    }

    @Override
    @Transactional
    public void markAllRead(Long userId) {
        notificationMapper.update(null,
                new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<Notification>()
                        .eq("user_id", userId)
                        .eq("is_read", 0)
                        .set("is_read", 1));
    }

    @Override
    public Announcement publishAnnouncement(Announcement a) {
        if (!StringUtils.hasText(a.getTitle())) {
            throw new BusinessException("公告标题不能为空");
        }
        if (a.getTitle().trim().length() > 60) {
            throw new BusinessException("公告标题不能超过 60 个字符");
        }
        if (!StringUtils.hasText(a.getContent())) {
            throw new BusinessException("公告内容不能为空");
        }
        if (a.getContent().length() > 2000) {
            throw new BusinessException("公告内容不能超过 2000 字");
        }
        a.setId(null);
        a.setTitle(a.getTitle().trim());
        a.setStatus("PUBLISHED");
        a.setCreateTime(LocalDateTime.now());
        announcementMapper.insert(a);
        return a;
    }

    @Override
    public List<Announcement> latestAnnouncements(int limit) {
        // 限制 1~50，避免传入超大/负数 limit
        int n = Math.min(Math.max(limit, 1), 50);
        return announcementMapper.selectList(
                new LambdaQueryWrapper<Announcement>()
                        .eq(Announcement::getStatus, "PUBLISHED")
                        .orderByDesc(Announcement::getCreateTime)
                        .last("LIMIT " + n));
    }
}
