package com.ticketflow.module.ticket.strategy;

public enum AssignStrategyType {
    ROUND_ROBIN, // 轮询分派
    LEAST_LOAD,  // 最少在办负载优先
    GROUP_MATCH  // 技能组匹配优先
}
