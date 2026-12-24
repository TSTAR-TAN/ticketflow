package com.ticketflow.module.ticket.state;

import com.ticketflow.common.BizException;
import com.ticketflow.common.ErrorCode;
import com.ticketflow.module.ticket.entity.Ticket;
import com.ticketflow.module.ticket.enums.TicketAction;
import com.ticketflow.module.ticket.enums.TicketStatus;
import com.ticketflow.security.LoginUser;

public interface TicketState {

    TicketStatus status();

    TicketStatus transit(Ticket ticket, TicketAction action, LoginUser operator);

    default BizException unsupported(TicketAction action) {
        return new BizException(ErrorCode.CONFLICT,
                String.format("当前状态 [%s] 不支持操作 [%s]", status(), action));
    }
}
