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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 二手闲置服务（M6）
 * 状态机: ON_SALE → RESERVED → SOLD；ON_SALE/RESERVED → OFF_SHELF
 * 并发抢拍：条件更新 WHERE status='ON_SALE' 保证唯一买家锁定
 */
@Service
@RequiredArgsConstructor
public class SecondhandServiceImpl {

    /** 允许的成色取值（与前端下拉保持一致） */
    private static final Set<String> CONDITIONS = Set.of("全新", "九五新", "九成新", "八成新");
    private static final BigDecimal MAX_PRICE = new BigDecimal("999999");

    private final SecondhandItemMapper itemMapper;
    private final EventPublisher eventPublisher;

    /** 展示字段合法性校验（price 可为空 = 不校验） */
    private void validateFields(SecondhandItem item) {
        if (item.getTitle() != null) {
            if (!StringUtils.hasText(item.getTitle())) {
                throw new BusinessException("商品标题不能为空");
            }
            if (item.getTitle().trim().length() > 50) {
                throw new BusinessException("商品标题不能超过 50 个字符");
            }
        }
        if (item.getPrice() != null) {
            if (item.getPrice().compareTo(BigDecimal.ZERO) < 0) {
                throw new BusinessException("商品价格不能为负数");
            }
            if (item.getPrice().compareTo(MAX_PRICE) > 0) {
                throw new BusinessException("商品价格超出上限（999999 元）");
            }
        }
        if (StringUtils.hasText(item.getConditionLevel()) && !CONDITIONS.contains(item.getConditionLevel())) {
            throw new BusinessException("成色只能填写：全新 / 九五新 / 九成新 / 八成新");
        }
        if (item.getDescription() != null && item.getDescription().length() > 1000) {
            throw new BusinessException("商品描述不能超过 1000 字");
        }
    }

    public SecondhandItem publish(SecondhandItem item) {
        validateFields(item);
        if (item.getPrice() == null) {
            throw new BusinessException("商品价格不能为空");
        }
        item.setId(null);                // 防止前端传入 id 覆盖已有记录
        item.setSellerId(UserContext.getUserId());
        item.setBuyerId(null);
        item.setStatus("ON_SALE");
        if (!StringUtils.hasText(item.getConditionLevel())) {
            item.setConditionLevel("九成新");
        }
        item.setTitle(item.getTitle().trim());
        item.setCreateTime(LocalDateTime.now());
        item.setUpdateTime(LocalDateTime.now());
        itemMapper.insert(item);
        return item;
    }

    public SecondhandItem update(SecondhandItem item) {
        if (item.getId() == null) {
            throw new BusinessException("缺少商品ID");
        }
        validateFields(item);
        SecondhandItem exist = get(item.getId());
        if (!UserContext.isAdmin() && !exist.getSellerId().equals(UserContext.getUserId())) {
            throw new BusinessException("仅卖家可编辑商品");
        }
        if ("SOLD".equals(exist.getStatus())) {
            throw new BusinessException("已售出商品不可编辑");
        }
        // 编辑接口只允许改展示类字段，状态/卖家/买家/创建时间不可篡改
        item.setStatus(null);
        item.setSellerId(null);
        item.setBuyerId(null);
        item.setCreateTime(null);
        item.setUpdateTime(LocalDateTime.now());
        itemMapper.updateById(item);
        return get(item.getId());
    }

    public Page<SecondhandItem> page(int page, int size, String keyword, String category,
                                     BigDecimal minPrice, BigDecimal maxPrice, String sort) {
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new BusinessException("最低价不能高于最高价");
        }
        LambdaQueryWrapper<SecondhandItem> qw = new LambdaQueryWrapper<>();
        // 用 IN 枚举替代 != 排除下架：可命中 idx_secondhand_status_time 索引（!= 在 MySQL 中通常退化为全表扫描）
        qw.in(SecondhandItem::getStatus, List.of("ON_SALE", "RESERVED", "SOLD"));
        if (StringUtils.hasText(keyword)) {
            qw.like(SecondhandItem::getTitle, keyword);
        }
        if (StringUtils.hasText(category)) {
            qw.eq(SecondhandItem::getCategory, category);
        }
        if (minPrice != null) {
            qw.ge(SecondhandItem::getPrice, minPrice);
        }
        if (maxPrice != null) {
            qw.le(SecondhandItem::getPrice, maxPrice);
        }
        // 排序在数据库完成，保证跨页排序正确（latest 默认最新发布）
        if ("priceAsc".equalsIgnoreCase(sort)) {
            qw.orderByAsc(SecondhandItem::getPrice).orderByDesc(SecondhandItem::getCreateTime);
        } else if ("priceDesc".equalsIgnoreCase(sort)) {
            qw.orderByDesc(SecondhandItem::getPrice).orderByDesc(SecondhandItem::getCreateTime);
        } else {
            qw.orderByDesc(SecondhandItem::getCreateTime);
        }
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