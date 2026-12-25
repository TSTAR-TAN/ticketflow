package com.ticketflow.module.ticket.dto;

import com.ticketflow.module.ticket.strategy.AssignStrategyType;
import lombok.Data;

@Data
public class AssignTicketRequest {
    /**
     * 手动指派的目标坐席 ID；若为空则按 strategyType 自动分派
     */
    private Long assigneeId;

    /**
     * 自动分派策略，默认 LEAST_LOAD
     */
    private AssignStrategyType strategyType = AssignStrategyType.LEAST_LOAD;
}
