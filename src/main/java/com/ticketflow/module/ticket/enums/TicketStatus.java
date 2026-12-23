package com.ticketflow.module.ticket.enums;

public enum TicketStatus {
    PENDING,         // 待受理
    IN_PROGRESS,     // 处理中
    WAITING_CONFIRM, // 待确认
    ESCALATED,       // 超时升级中
    RESOLVED,        // 已解决
    CLOSED           // 已关闭
}
