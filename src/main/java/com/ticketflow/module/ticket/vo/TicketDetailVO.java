package com.ticketflow.module.ticket.vo;

import com.ticketflow.module.ticket.entity.Ticket;
import com.ticketflow.module.ticket.entity.TicketComment;
import com.ticketflow.module.ticket.entity.TicketEvent;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
public class TicketDetailVO {
    private Ticket ticket;
    private List<TicketEvent> events;
    private List<TicketComment> comments;
}
