package com.campushub.modules.comment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campushub.modules.comment.entity.Comment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface CommentMapper extends BaseMapper<Comment> {

    /**
     * 评论列表（关联用户昵称/头像）
     */
    @Select("SELECT c.id, c.user_id AS userId, u.username, u.nickname, u.avatar, c.target_type AS targetType, "
            + "c.target_id AS targetId, c.content, c.parent_id AS parentId, c.create_time AS createTime "
            + "FROM comment c LEFT JOIN sys_user u ON u.id = c.user_id "
            + "WHERE c.target_type = #{targetType} AND c.target_id = #{targetId} "
            + "ORDER BY c.create_time DESC")
    List<Map<String, Object>> selectCommentVO(@Param("targetType") String targetType, @Param("targetId") Long targetId);
}