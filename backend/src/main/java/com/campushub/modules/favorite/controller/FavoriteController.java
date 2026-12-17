package com.campushub.modules.favorite.controller;

import com.campushub.common.result.Result;
import com.campushub.modules.favorite.service.FavoriteService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 收藏接口：活动 / 二手 / 失物招领
 */
@RestController
@RequestMapping("/favorite")
@RequiredArgsConstructor
public class FavoriteController {

    private final FavoriteService favoriteService;

    /** 收藏/取消收藏（切换） */
    @PostMapping("/{targetType}/{targetId}")
    public Result<Map<String, Object>> toggle(@PathVariable String targetType, @PathVariable Long targetId) {
        return Result.success(favoriteService.toggle(targetType, targetId));
    }

    /** 是否已收藏 */
    @GetMapping("/check")
    public Result<Map<String, Object>> check(@RequestParam String targetType, @RequestParam Long targetId) {
        return Result.success(Map.of("favorited", favoriteService.isFavorited(targetType, targetId)));
    }

    /** 我的收藏 */
    @GetMapping("/mine")
    public Result<List<Map<String, Object>>> mine(@RequestParam(required = false) String targetType) {
        return Result.success(favoriteService.mine(targetType));
    }
}