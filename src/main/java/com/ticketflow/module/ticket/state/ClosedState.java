package com.ticketflow.module.ticket.state;

import com.ticketflow.module.ticket.entity.Ticket;
import com.ticketflow.module.ticket.enums.TicketAction;
import com.ticketflow.module.ticket.enums.TicketStatus;
import com.ticketflow.security.LoginUser;
import org.springframework.stereotype.Component;

@Component
public class ClosedState implements TicketState {

    @Override
    public TicketStatus status() {
        return TicketStatus.CLOSED;
    }

    @Override
    public TicketStatus transit(Ticket ticket, TicketAction action, LoginUser operator) {
        // 已关闭工单为终态，不允许任何流转
        throw unsupported(action);
    }
}
