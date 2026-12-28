package com.ticketflow.module.sla.vo;

import com.ticketflow.module.ticket.enums.TicketPriority;
import com.ticketflow.module.ticket.enums.TicketStatus;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class SlaRiskTicketVO {
    private Long ticketId;
    private String ticketNo;
    private String title;
    private TicketPriority priority;
    private TicketStatus status;
    private LocalDateTime firstResponseDueAt;
    private long remainingMinutes;
    private boolean overdue;
}
