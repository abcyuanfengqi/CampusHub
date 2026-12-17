package com.campushub.modules.secondhand.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campushub.common.event.EventPublisher;
import com.campushub.common.exception.BusinessException;
import com.campushub.common.utils.UserContext;
import com.campushub.modules.secondhand.entity.SecondhandItem;
import com.campushub.modules.secondhand.mapper.SecondhandItemMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 二手闲置服务（M6）
 * 状态机: ON_SALE → RESERVED → SOLD；ON_SALE/RESERVED → OFF_SHELF
 * 并发抢拍：条件更新 WHERE status='ON_SALE' 保证唯一买家锁定
 */
@Service
@RequiredArgsConstructor
public class SecondhandServiceImpl {

    private final SecondhandItemMapper itemMapper;
    private final EventPublisher eventPublisher;

    public SecondhandItem publish(SecondhandItem item) {
        if (!StringUtils.hasText(item.getTitle())) {
            throw new BusinessException("商品标题不能为空");
        }
        item.setSellerId(UserContext.getUserId());
        item.setStatus("ON_SALE");
        if (!StringUtils.hasText(item.getConditionLevel())) {
            item.setConditionLevel("九成新");
        }
        item.setCreateTime(LocalDateTime.now());
        item.setUpdateTime(LocalDateTime.now());
        itemMapper.insert(item);
        return item;
    }

    public SecondhandItem update(SecondhandItem item) {
        if (item.getId() == null) {
            throw new BusinessException("缺少商品ID");
        }
        SecondhandItem exist = get(item.getId());
        if (!UserContext.isAdmin() && !exist.getSellerId().equals(UserContext.getUserId())) {
            throw new BusinessException("仅卖家可编辑商品");
        }
        if ("SOLD".equals(exist.getStatus())) {
            throw new BusinessException("已售出商品不可编辑");
        }
        // 编辑接口只允许改展示类字段，状态/卖家/买家不可篡改
        item.setStatus(null);
        item.setSellerId(null);
        item.setBuyerId(null);
        item.setUpdateTime(LocalDateTime.now());
        itemMapper.updateById(item);
        return get(item.getId());
    }

    public Page<SecondhandItem> page(int page, int size, String keyword, String category) {
        LambdaQueryWrapper<SecondhandItem> qw = new LambdaQueryWrapper<>();
        qw.ne(SecondhandItem::getStatus, "OFF_SHELF");
        if (StringUtils.hasText(keyword)) {
            qw.like(SecondhandItem::getTitle, keyword);
        }
        if (StringUtils.hasText(category)) {
            qw.eq(SecondhandItem::getCategory, category);
        }
        qw.orderByDesc(SecondhandItem::getCreateTime);
        return itemMapper.selectPage(new Page<>(page, size), qw);
    }

    public SecondhandItem get(Long id) {
        SecondhandItem item = itemMapper.selectById(id);
        if (item == null) {
            throw new BusinessException("商品不存在");
        }
        return item;
    }

    @Transactional
    public SecondhandItem reserve(Long id) {
        SecondhandItem item = get(id);
        Long userId = UserContext.getUserId();
        if (item.getSellerId().equals(userId)) {
            throw new BusinessException("不能预约自己发布的商品");
        }
        if (!"ON_SALE".equals(item.getStatus())) {
            throw new BusinessException("商品已不在售（状态: " + item.getStatus() + "）");
        }
        // 条件更新：只有仍为 ON_SALE 才抢拍成功，并发下只会有一个买家锁定
        int updated = itemMapper.update(null,
                new UpdateWrapper<SecondhandItem>()
                        .eq("id", id)
                        .eq("status", "ON_SALE")
                        .set("status", "RESERVED")
                        .set("buyer_id", userId)
                        .set("update_time", LocalDateTime.now()));
        if (updated == 0) {
            throw new BusinessException("手慢了，商品已被其他同学预约");
        }
        SecondhandItem after = get(id);
        // 异步通知卖家
        Map<String, Object> payload = new HashMap<>();
        payload.put("itemId", id);
        payload.put("title", after.getTitle());
        payload.put("sellerId", after.getSellerId());
        payload.put("buyerId", userId);
        eventPublisher.publish("SECONDHAND_RESERVED_EVENT", after.getSellerId(), payload);
        return after;
    }

    @Transactional
    public SecondhandItem cancelReserve(Long id) {
        SecondhandItem item = get(id);
        Long userId = UserContext.getUserId();
        if (!"RESERVED".equals(item.getStatus())) {
            throw new BusinessException("当前状态不是已预约，无需取消");
        }
        boolean isBuyer = userId.equals(item.getBuyerId());
        boolean isSeller = userId.equals(item.getSellerId());
        if (!isBuyer && !isSeller && !UserContext.isAdmin()) {
            throw new BusinessException("仅买家或卖家可取消预约");
        }
        item.setStatus("ON_SALE");
        item.setBuyerId(null);
        item.setUpdateTime(LocalDateTime.now());
        itemMapper.updateById(item);
        return item;
    }

    @Transactional
    public SecondhandItem sell(Long id) {
        SecondhandItem item = get(id);
        if (!UserContext.isAdmin() && !item.getSellerId().equals(UserContext.getUserId())) {
            throw new BusinessException("仅卖家可确认成交");
        }
        if (!"RESERVED".equals(item.getStatus())) {
            throw new BusinessException("仅被预约的商品可确认成交");
        }
        int updated = itemMapper.update(null,
                new UpdateWrapper<SecondhandItem>()
                        .eq("id", id)
                        .eq("status", "RESERVED")
                        .set("status", "SOLD")
                        .set("update_time", LocalDateTime.now()));
        if (updated == 0) {
            throw new BusinessException("商品状态已变化，请刷新重试");
        }
        // 异步通知买卖双方（ADR-006）
        Map<String, Object> payload = new HashMap<>();
        payload.put("itemId", id);
        payload.put("title", item.getTitle());
        payload.put("sellerId", item.getSellerId());
        payload.put("buyerId", item.getBuyerId());
        eventPublisher.publish("TRADE_EVENT", item.getSellerId(), payload);
        return get(id);
    }

    @Transactional
    public SecondhandItem offShelf(Long id) {
        SecondhandItem item = get(id);
        if (!UserContext.isAdmin() && !item.getSellerId().equals(UserContext.getUserId())) {
            throw new BusinessException("仅卖家可下架商品");
        }
        if (!"ON_SALE".equals(item.getStatus()) && !"RESERVED".equals(item.getStatus())) {
            throw new BusinessException("当前状态不可下架");
        }
        item.setStatus("OFF_SHELF");
        item.setUpdateTime(LocalDateTime.now());
        itemMapper.updateById(item);
        return item;
    }

    public Page<SecondhandItem> mine(Long userId, int page, int size) {
        return itemMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<SecondhandItem>()
                        .eq(SecondhandItem::getSellerId, userId)
                        .orderByDesc(SecondhandItem::getCreateTime));
    }
}