package com.campushub.modules.activity.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campushub.common.annotation.AuditLog;
import com.campushub.common.annotation.RequireRole;
import com.campushub.common.result.Result;
import com.campushub.common.utils.UserContext;
import com.campushub.modules.activity.entity.Activity;
import com.campushub.modules.activity.entity.ActivityRegistration;
import com.campushub.modules.activity.service.ActivityService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 活动组织接口（M4）
 */
@RestController
@RequestMapping("/activity")
@RequiredArgsConstructor
public class ActivityController {

    private final ActivityService activityService;

    /** 创建活动（DRAFT，当前用户为组织者；仅管理员或社长） */
    @PostMapping
    @RequireRole({"ADMIN", "CLUB_LEADER"})
    public Result<Activity> create(@RequestBody Activity activity) {
        return Result.success(activityService.createActivity(activity));
    }

    /** 发布（DRAFT→PUBLISHED，组织者/管理员） */
    @PutMapping("/{id}/publish")
    @AuditLog(module = "活动管理", action = "发布活动")
    public Result<Activity> publish(@PathVariable Long id) {
        return Result.success(activityService.publish(id));
    }

    /** 开放报名（→REGISTERING，组织者/管理员） */
    @PutMapping("/{id}/open")
    @AuditLog(module = "活动管理", action = "开放报名")
    public Result<Activity> open(@PathVariable Long id) {
        return Result.success(activityService.openRegister(id));
    }

    /** 结束（→FINISHED，组织者/管理员） */
    @PutMapping("/{id}/finish")
    @AuditLog(module = "活动管理", action = "结束活动")
    public Result<Activity> finish(@PathVariable Long id) {
        return Result.success(activityService.finish(id));
    }

    /** 取消（→CANCELLED，组织者/管理员） */
    @PutMapping("/{id}/cancel")
    @AuditLog(module = "活动管理", action = "取消活动")
    public Result<Activity> cancel(@PathVariable Long id) {
        return Result.success(activityService.cancel(id));
    }

    /** 更新活动（组织者/管理员） */
    @PutMapping
    public Result<Activity> update(@RequestBody Activity activity) {
        return Result.success(activityService.updateActivity(activity));
    }

    /** 分页查询 */
    @GetMapping
    public Result<Page<Activity>> page(@RequestParam(defaultValue = "1") int page,
                                       @RequestParam(defaultValue = "10") int size,
                                       @RequestParam(required = false) String keyword,
                                       @RequestParam(required = false) String status) {
        return Result.success(activityService.pageActivities(page, size, keyword, status));
    }

    /** 我的报名记录（注意放在 /{id} 之前） */
    @GetMapping("/registrations/mine")
    public Result<List<ActivityRegistration>> myRegistrations() {
        return Result.success(activityService.myRegistrations(UserContext.getUserId()));
    }

    /** 我发布的活动 */
    @GetMapping("/mine")
    public Result<List<Activity>> mine() {
        return Result.success(activityService.myActivities(UserContext.getUserId()));
    }

    /** 详情 */
    @GetMapping("/{id}")
    public Result<Activity> detail(@PathVariable Long id) {
        return Result.success(activityService.getActivity(id));
    }

    /** 活动报名（Redis原子扣减+异步通知） */
    @PostMapping("/{id}/register")
    public Result<Map<String, Object>> register(@PathVariable Long id) {
        return Result.success(activityService.register(id));
    }

    /** 取消报名（名额归还） */
    @DeleteMapping("/{id}/register")
    public Result<Void> cancelRegister(@PathVariable Long id) {
        activityService.cancelRegistration(id);
        return Result.success();
    }

    /** 组织者生成动态签到码（6 位，10 分钟有效） */
    @PostMapping("/{id}/checkin-code")
    public Result<Map<String, Object>> checkinCode(@PathVariable Long id) {
        return Result.success(activityService.generateCheckinCode(id));
    }

    /** 签到核销（必须携带组织者生成的签到码） */
    @PostMapping("/{id}/checkin")
    public Result<Map<String, Object>> checkin(@PathVariable Long id,
                                               @RequestParam(required = false) String code) {
        return Result.success(activityService.checkIn(id, code));
    }

    /** 组织者手动签到核销（无需签到码） */
    @PutMapping("/{id}/registrations/{userId}/checkin")
    @AuditLog(module = "活动组织", action = "手动签到")
    public Result<Map<String, Object>> manualCheckin(@PathVariable Long id, @PathVariable Long userId) {
        return Result.success(activityService.manualCheckin(id, userId));
    }

    /** 报名/签到名单（组织者/管理员） */
    @GetMapping("/{id}/registrations")
    public Result<List<Map<String, Object>>> registrations(@PathVariable Long id) {
        return Result.success(activityService.registrations(id));
    }
}