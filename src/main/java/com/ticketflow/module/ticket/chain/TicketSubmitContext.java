package com.ticketflow.module.ticket.chain;

import com.ticketflow.module.sla.entity.SlaPolicy;
import com.ticketflow.module.ticket.dto.CreateTicketRequest;
import com.ticketflow.security.LoginUser;
import lombok.Data;

@Data
public class TicketSubmitContext {
    private final CreateTicketRequest request;
    private final LoginUser operator;
    private SlaPolicy slaPolicy;

    public TicketSubmitContext(CreateTicketRequest request, LoginUser operator) {
        this.request = request;
        this.operator = operator;
    }
}
