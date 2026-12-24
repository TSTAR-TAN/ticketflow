package com.ticketflow.module.ticket.state;

import com.ticketflow.module.ticket.entity.Ticket;
import com.ticketflow.module.ticket.enums.TicketAction;
import com.ticketflow.module.ticket.enums.TicketStatus;
import com.ticketflow.security.LoginUser;
import org.springframework.stereotype.Component;

@Component
public class WaitingConfirmState implements TicketState {

    @Override
    public TicketStatus status() {
        return TicketStatus.WAITING_CONFIRM;
    }

    @Override
    public TicketStatus transit(Ticket ticket, TicketAction action, LoginUser operator) {
        return switch (action) {
            case CONFIRM -> TicketStatus.RESOLVED;
            case REOPEN -> TicketStatus.IN_PROGRESS;
            case CLOSE -> TicketStatus.CLOSED;
            default -> throw unsupported(action);
        };
    }
}
