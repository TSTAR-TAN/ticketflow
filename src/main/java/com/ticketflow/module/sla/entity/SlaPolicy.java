package com.ticketflow.module.sla.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.ticketflow.module.ticket.enums.TicketPriority;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_sla_policy")
public class SlaPolicy {
    @TableId(type = IdType.AUTO)
    private Long id;
    private TicketPriority priority;
    private Integer firstResponseMinutes;
    private Integer resolveMinutes;
    private Integer warnBeforeMinutes;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
