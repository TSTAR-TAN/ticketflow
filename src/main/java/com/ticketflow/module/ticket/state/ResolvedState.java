package com.ticketflow.module.ticket.state;

import com.ticketflow.module.ticket.entity.Ticket;
import com.ticketflow.module.ticket.enums.TicketAction;
import com.ticketflow.module.ticket.enums.TicketStatus;
import com.ticketflow.security.LoginUser;
import org.springframework.stereotype.Component;

@Component
public class ResolvedState implements TicketState {

    @Override
    public TicketStatus status() {
        return TicketStatus.RESOLVED;
    }

    @Override
    public TicketStatus transit(Ticket ticket, TicketAction action, LoginUser operator) {
        return switch (action) {
            case REOPEN -> TicketStatus.IN_PROGRESS;
            case CLOSE -> TicketStatus.CLOSED;
            default -> throw unsupported(action);
        };
    }
}
