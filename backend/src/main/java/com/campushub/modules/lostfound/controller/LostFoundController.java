package com.campushub.modules.lostfound.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campushub.common.annotation.AuditLog;
import com.campushub.common.result.Result;
import com.campushub.common.utils.UserContext;
import com.campushub.modules.lostfound.entity.LostFound;
import com.campushub.modules.lostfound.service.impl.LostFoundServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 失物招领接口（M7）
 */
@RestController
@RequestMapping("/lostfound")
@RequiredArgsConstructor
public class LostFoundController {

    private final LostFoundServiceImpl lostFoundService;

    /** 发布失物/招领（PENDING） */
    @PostMapping
    public Result<LostFound> publish(@RequestBody LostFound lf) {
        return Result.success(lostFoundService.publish(lf));
    }

    /** 编辑（发布人本人） */
    @PutMapping
    public Result<LostFound> update(@RequestBody LostFound lf) {
        return Result.success(lostFoundService.update(lf));
    }

    /** 分页查询（type=LOST/FOUND） */
    @GetMapping
    public Result<Page<LostFound>> page(@RequestParam(defaultValue = "1") int page,
                                        @RequestParam(defaultValue = "10") int size,
                                        @RequestParam(required = false) String type,
                                        @RequestParam(required = false) String keyword,
                                        @RequestParam(required = false) String location) {
        return Result.success(lostFoundService.page(page, size, type, keyword, location));
    }

    /** 我发布的（放在 /{id} 之前） */
    @GetMapping("/mine")
    public Result<Page<LostFound>> mine(@RequestParam(defaultValue = "1") int page,
                                        @RequestParam(defaultValue = "10") int size) {
        return Result.success(lostFoundService.mine(UserContext.getUserId(), page, size));
    }

    /** 详情 */
    @GetMapping("/{id}")
    public Result<LostFound> detail(@PathVariable Long id) {
        return Result.success(lostFoundService.get(id));
    }

    /** 认领（PENDING→CLAIMED） */
    @PostMapping("/{id}/claim")
    public Result<LostFound> claim(@PathVariable Long id) {
        return Result.success(lostFoundService.claim(id));
    }

    /** 驳回认领（CLAIMED→PENDING，发布人或管理员） */
    @PostMapping("/{id}/reject-claim")
    @AuditLog(module = "失物招领", action = "驳回认领")
    public Result<LostFound> rejectClaim(@PathVariable Long id) {
        return Result.success(lostFoundService.rejectClaim(id));
    }

    /** 核实结案（→RESOLVED，发布人或管理员） */
    @PostMapping("/{id}/resolve")
    @AuditLog(module = "失物招领", action = "结案")
    public Result<LostFound> resolve(@PathVariable Long id) {
        return Result.success(lostFoundService.resolve(id));
    }
}