package com.ticketflow.module.notify.strategy;

import com.ticketflow.module.notify.enums.NotifyChannel;

public interface NotifyStrategy {

    NotifyChannel channel();

    void send(Long userId, Long ticketId, String title, String content);
}
