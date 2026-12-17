package com.campushub.modules.favorite.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 收藏实体（favorite 表，唯一键 uk_user_type_target 防重复收藏）
 */
@Data
@TableName("favorite")
public class Favorite {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    /** ACTIVITY / SECONDHAND / LOST_FOUND */
    private String targetType;
    private Long targetId;
    private LocalDateTime createTime;
}