package com.campushub.modules.favorite.service;

import java.util.List;
import java.util.Map;

public interface FavoriteService {
    /** 收藏/取消收藏（切换），返回 {favorited: true/false} */
    Map<String, Object> toggle(String targetType, Long targetId);

    /** 是否已收藏 */
    boolean isFavorited(String targetType, Long targetId);

    /** 我的收藏列表（带标题） */
    List<Map<String, Object>> mine(String targetType);
}