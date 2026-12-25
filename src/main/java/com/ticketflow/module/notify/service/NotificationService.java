package com.ticketflow.module.notify.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ticketflow.common.BizException;
import com.ticketflow.common.ErrorCode;
import com.ticketflow.module.notify.entity.Notification;
import com.ticketflow.module.notify.mapper.NotificationMapper;
import com.ticketflow.security.LoginUserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationMapper notificationMapper;

    public Page<Notification> myNotifications(int pageNum, int pageSize) {
        int safePageNum = Math.max(1, pageNum);
        int safePageSize = Math.max(1, Math.min(pageSize, 100));
        Long userId = LoginUserContext.getUserId();
        return notificationMapper.selectPage(new Page<>(safePageNum, safePageSize),
                new LambdaQueryWrapper<Notification>()
                        .eq(Notification::getUserId, userId)
                        .orderByDesc(Notification::getId));
    }

    public void markRead(Long id) {
        Long userId = LoginUserContext.getUserId();
        Notification notification = notificationMapper.selectById(id);
        if (notification == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "通知不存在");
        }
        if (!notification.getUserId().equals(userId)) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权操作他人通知");
        }
        notification.setIsRead(1);
        notificationMapper.updateById(notification);
    }
}
