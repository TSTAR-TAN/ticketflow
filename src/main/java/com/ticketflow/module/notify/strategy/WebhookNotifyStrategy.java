package com.ticketflow.module.notify.strategy;

import com.ticketflow.module.notify.enums.NotifyChannel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class WebhookNotifyStrategy implements NotifyStrategy {

    @Override
    public NotifyChannel channel() {
        return NotifyChannel.WEBHOOK;
    }

    @Override
    public void send(Long userId, Long ticketId, String title, String content) {
        // 预留企微/飞书群机器人 Webhook HTTP 调用口
        log.info("[WEBHOOK MOCK] userId={}, ticketId={}, title={}, content={}", userId, ticketId, title, content);
    }
}
