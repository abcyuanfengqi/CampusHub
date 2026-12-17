package com.campushub.modules.comment.service;

import com.campushub.modules.comment.entity.Comment;

import java.util.List;
import java.util.Map;

public interface CommentService {
    Comment add(Comment comment);

    List<Map<String, Object>> list(String targetType, Long targetId);

    void delete(Long id);
}