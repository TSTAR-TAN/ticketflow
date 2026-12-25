package com.ticketflow.module.notify.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ticketflow.common.Result;
import com.ticketflow.module.notify.entity.Notification;
import com.ticketflow.module.notify.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@Tag(name = "站内通知")
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @Operation(summary = "分页查询我的站内信")
    @GetMapping
    public Result<Page<Notification>> myNotifications(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        return Result.ok(notificationService.myNotifications(pageNum, pageSize));
    }

    @Operation(summary = "标记站内信已读")
    @PostMapping("/{id}/read")
    public Result<Void> markRead(@PathVariable Long id) {
        notificationService.markRead(id);
        return Result.ok();
    }
}
