package com.campushub.modules.admin.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campushub.common.annotation.RequireRole;
import com.campushub.common.audit.OperationLog;
import com.campushub.common.audit.OperationLogMapper;
import com.campushub.common.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理后台接口：操作审计日志查询
 */
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {

    private final OperationLogMapper operationLogMapper;

    /** 操作日志分页（管理员） */
    @GetMapping("/operation-logs")
    @RequireRole("ADMIN")
    public Result<Page<OperationLog>> operationLogs(@RequestParam(defaultValue = "1") int page,
                                                    @RequestParam(defaultValue = "10") int size,
                                                    @RequestParam(required = false) String keyword) {
        LambdaQueryWrapper<OperationLog> qw = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            qw.like(OperationLog::getModule, keyword).or()
                    .like(OperationLog::getAction, keyword).or()
                    .like(OperationLog::getMethod, keyword);
        }
        qw.orderByDesc(OperationLog::getCreateTime);
        return Result.success(operationLogMapper.selectPage(new Page<>(page, size), qw));
    }
}