package com.ticketflow.module.ticket.state;

import com.ticketflow.module.ticket.entity.Ticket;
import com.ticketflow.module.ticket.enums.TicketAction;
import com.ticketflow.module.ticket.enums.TicketStatus;
import com.ticketflow.security.LoginUser;
import org.springframework.stereotype.Component;

@Component
public class InProgressState implements TicketState {

    @Override
    public TicketStatus status() {
        return TicketStatus.IN_PROGRESS;
    }

    @Override
    public TicketStatus transit(Ticket ticket, TicketAction action, LoginUser operator) {
        return switch (action) {
            case ASSIGN -> TicketStatus.IN_PROGRESS;
            case RESOLVE -> TicketStatus.WAITING_CONFIRM;
            case ESCALATE -> TicketStatus.ESCALATED;
            case CLOSE -> TicketStatus.CLOSED;
            default -> throw unsupported(action);
        };
    }
}
