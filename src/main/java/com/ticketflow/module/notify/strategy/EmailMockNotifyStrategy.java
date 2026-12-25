package com.ticketflow.module.notify.strategy;

import com.ticketflow.module.notify.enums.NotifyChannel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class EmailMockNotifyStrategy implements NotifyStrategy {

    @Override
    public NotifyChannel channel() {
        return NotifyChannel.EMAIL;
    }

    @Override
    public void send(Long userId, Long ticketId, String title, String content) {
        // 预留 JavaMailSender 扩展口，当前用结构化日志模拟邮件发送
        log.info("[EMAIL MOCK] userId={}, ticketId={}, title={}, content={}", userId, ticketId, title, content);
    }
}
