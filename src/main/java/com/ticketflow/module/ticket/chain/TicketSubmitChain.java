package com.ticketflow.module.ticket.chain;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class TicketSubmitChain {

    // Spring 会自动按 @Order 顺序注入所有 TicketSubmitHandler 实现
    private final List<TicketSubmitHandler> handlers;

    public void execute(TicketSubmitContext context) {
        for (TicketSubmitHandler handler : handlers) {
            handler.handle(context);
        }
    }
}
