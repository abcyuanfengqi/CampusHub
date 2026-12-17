package com.campushub.modules.comment.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 评论实体（comment 表）：支撑活动评价、二手留言、社团动态评论
 */
@Data
@TableName("comment")
public class Comment {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    /** ACTIVITY / SECONDHAND / CLUB_POST */
    private String targetType;
    private Long targetId;
    private String content;
    private Long parentId;
    private LocalDateTime createTime;
}