package com.ticketflow.module.stats.vo;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class AgentStatsVO {
    private Long agentId;
    private String nickname;
    private Long totalHandled;
    private Long resolvedCount;
    private Long slaMetCount;
    private BigDecimal slaComplianceRate;
    private BigDecimal avgFirstResponseMinutes;
}
