package com.ticketflow.module.ticket.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.ticketflow.module.ticket.enums.TicketPriority;
import com.ticketflow.module.ticket.enums.TicketStatus;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_ticket")
public class Ticket {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String ticketNo;
    private String title;
    private String content;
    private Long categoryId;
    private TicketPriority priority;
    private TicketStatus status;
    private Long creatorId;
    private Long assigneeId;
    private Long slaPolicyId;
    private LocalDateTime firstResponseDueAt;
    private LocalDateTime resolveDueAt;
    private LocalDateTime respondedAt;
    private LocalDateTime resolvedAt;
    private LocalDateTime closedAt;
    private Integer escalated;

    @Version
    private Integer version;

    @TableLogic
    private Integer isDeleted;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
