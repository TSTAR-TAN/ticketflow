package com.ticketflow.module.ticket.enums;

public enum TicketAction {
    CREATE,    // 创建工单
    GRAB,      // 坐席抢单
    ASSIGN,    // 管理员指派
    RESOLVE,   // 坐席提交解决方案
    CONFIRM,   // 提单人确认解决
    REOPEN,    // 提单人打回重开
    ESCALATE,  // SLA 超时升级
    CLOSE      // 关闭工单
}
