package com.campushub.modules.favorite.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campushub.common.exception.BusinessException;
import com.campushub.common.utils.UserContext;
import com.campushub.modules.favorite.entity.Favorite;
import com.campushub.modules.favorite.mapper.FavoriteMapper;
import com.campushub.modules.favorite.service.FavoriteService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class FavoriteServiceImpl implements FavoriteService {

    private static final Set<String> TYPES = Set.of("ACTIVITY", "SECONDHAND", "LOST_FOUND");

    private final FavoriteMapper favoriteMapper;

    @Override
    @Transactional
    public Map<String, Object> toggle(String targetType, Long targetId) {
        if (!TYPES.contains(targetType)) {
            throw new BusinessException("收藏类型不合法");
        }
        Long userId = UserContext.getUserId();
        Favorite exist = favoriteMapper.selectOne(new LambdaQueryWrapper<Favorite>()
                .eq(Favorite::getUserId, userId)
                .eq(Favorite::getTargetType, targetType)
                .eq(Favorite::getTargetId, targetId));
        boolean favorited;
        if (exist != null) {
            favoriteMapper.deleteById(exist.getId());
            favorited = false;
        } else {
            Favorite f = new Favorite();
            f.setUserId(userId);
            f.setTargetType(targetType);
            f.setTargetId(targetId);
            f.setCreateTime(LocalDateTime.now());
            favoriteMapper.insert(f);
            favorited = true;
        }
        Map<String, Object> result = new HashMap<>();
        result.put("favorited", favorited);
        return result;
    }

    @Override
    public boolean isFavorited(String targetType, Long targetId) {
        Long userId = UserContext.getUserId();
        return favoriteMapper.selectCount(new LambdaQueryWrapper<Favorite>()
                .eq(Favorite::getUserId, userId)
                .eq(Favorite::getTargetType, targetType)
                .eq(Favorite::getTargetId, targetId)) > 0;
    }

    @Override
    public List<Map<String, Object>> mine(String targetType) {
        String type = (targetType == null || targetType.isBlank()) ? null : targetType;
        return favoriteMapper.selectMine(UserContext.getUserId(), type);
    }
}