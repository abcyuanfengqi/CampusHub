package com.campushub.modules.comment.controller;

import com.campushub.common.result.Result;
import com.campushub.modules.comment.entity.Comment;
import com.campushub.modules.comment.service.CommentService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 评论接口：活动评价 / 二手留言 / 社团动态评论
 */
@RestController
@RequestMapping("/comment")
@RequiredArgsConstructor
public class CommentController {

    private final CommentService commentService;

    /** 发表评论 */
    @PostMapping
    public Result<Comment> add(@RequestBody Comment comment) {
        return Result.success(commentService.add(comment));
    }

    /** 评论列表 */
    @GetMapping
    public Result<List<Map<String, Object>>> list(@RequestParam String targetType, @RequestParam Long targetId) {
        return Result.success(commentService.list(targetType, targetId));
    }

    /** 删除评论（作者或管理员） */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        commentService.delete(id);
        return Result.success();
    }
}