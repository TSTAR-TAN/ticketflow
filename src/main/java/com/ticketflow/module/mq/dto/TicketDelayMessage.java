package com.ticketflow.module.mq.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TicketDelayMessage {
    private String msgId;
    private Long ticketId;
    private String ticketNo;
    private String type; // SLA_WARN / AUTO_CLOSE
}
