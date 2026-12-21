package com.campus.learning.space.controller;

import com.campus.learning.space.common.Result;
import com.campus.learning.space.service.NotificationService;
import com.campus.learning.space.vo.NotificationSummaryVo;
import com.campus.learning.space.vo.NotificationVo;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 个人通知接口，严格按当前登录用户隔离。
 */
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    public Result<List<NotificationVo>> list(@RequestParam(required = false) String category,
                                             @RequestParam(required = false) String readFlag) {
        return Result.success(notificationService.list(category, readFlag));
    }

    @GetMapping("/unread-count")
    public Result<NotificationSummaryVo> summary() {
        return Result.success(notificationService.summary());
    }

    @GetMapping("/{id}")
    public Result<NotificationVo> detail(@PathVariable Long id) {
        return Result.success(notificationService.detail(id));
    }

    @PostMapping("/{id}/read")
    public Result<NotificationVo> markRead(@PathVariable Long id) {
        return Result.success("已标记为已读", notificationService.markRead(id));
    }

    @PostMapping("/read-all")
    public Result<Integer> markAllRead() {
        return Result.success("全部通知已标记为已读", notificationService.markAllRead());
    }
}
