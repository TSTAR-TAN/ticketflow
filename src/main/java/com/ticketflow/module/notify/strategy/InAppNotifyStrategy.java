package com.ticketflow.module.notify.strategy;

import com.ticketflow.module.notify.entity.Notification;
import com.ticketflow.module.notify.enums.NotifyChannel;
import com.ticketflow.module.notify.mapper.NotificationMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class InAppNotifyStrategy implements NotifyStrategy {

    private final NotificationMapper notificationMapper;

    @Override
    public NotifyChannel channel() {
        return NotifyChannel.IN_APP;
    }

    @Override
    public void send(Long userId, Long ticketId, String title, String content) {
        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setTicketId(ticketId);
        notification.setChannel(NotifyChannel.IN_APP);
        notification.setTitle(title);
        notification.setContent(content);
        notification.setIsRead(0);
        notificationMapper.insert(notification);
    }
}
