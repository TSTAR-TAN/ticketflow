package com.ticketflow.module.ticket.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.ticketflow.module.ticket.enums.TicketAction;
import com.ticketflow.module.ticket.enums.TicketStatus;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_ticket_event")
public class TicketEvent {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long ticketId;
    private Long operatorId;
    private TicketAction action;
    private TicketStatus fromStatus;
    private TicketStatus toStatus;
    private String remark;
    private LocalDateTime createdAt;
}
