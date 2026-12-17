package com.campushub.modules.comment.service.impl;

import com.campushub.common.exception.BusinessException;
import com.campushub.common.utils.UserContext;
import com.campushub.modules.comment.entity.Comment;
import com.campushub.modules.comment.mapper.CommentMapper;
import com.campushub.modules.comment.service.CommentService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class CommentServiceImpl implements CommentService {

    private static final Set<String> TYPES = Set.of("ACTIVITY", "SECONDHAND", "CLUB_POST");
    private static final int MAX_LENGTH = 500;

    private final CommentMapper commentMapper;

    @Override
    public Comment add(Comment comment) {
        if (!TYPES.contains(comment.getTargetType())) {
            throw new BusinessException("评论对象类型不合法");
        }
        if (!StringUtils.hasText(comment.getContent()) || comment.getContent().trim().isEmpty()) {
            throw new BusinessException("评论内容不能为空");
        }
        if (comment.getContent().length() > MAX_LENGTH) {
            throw new BusinessException("评论内容不能超过 500 字");
        }
        comment.setUserId(UserContext.getUserId());
        comment.setContent(comment.getContent().trim());
        if (comment.getParentId() == null) {
            comment.setParentId(0L);
        }
        comment.setCreateTime(LocalDateTime.now());
        commentMapper.insert(comment);
        return comment;
    }

    @Override
    public List<Map<String, Object>> list(String targetType, Long targetId) {
        return commentMapper.selectCommentVO(targetType, targetId);
    }

    @Override
    public void delete(Long id) {
        Comment comment = commentMapper.selectById(id);
        if (comment == null) {
            throw new BusinessException("评论不存在");
        }
        if (!UserContext.isAdmin() && !comment.getUserId().equals(UserContext.getUserId())) {
            throw new BusinessException("仅评论作者或管理员可删除评论");
        }
        commentMapper.deleteById(id);
    }
}