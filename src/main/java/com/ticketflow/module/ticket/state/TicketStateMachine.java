package com.ticketflow.module.ticket.state;

import com.ticketflow.common.BizException;
import com.ticketflow.common.ErrorCode;
import com.ticketflow.module.ticket.entity.Ticket;
import com.ticketflow.module.ticket.enums.TicketAction;
import com.ticketflow.module.ticket.enums.TicketStatus;
import com.ticketflow.security.LoginUser;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
public class TicketStateMachine {

    private final Map<TicketStatus, TicketState> stateMap = new EnumMap<>(TicketStatus.class);

    public TicketStateMachine(List<TicketState> states) {
        for (TicketState state : states) {
            stateMap.put(state.status(), state);
        }
    }

    public TicketStatus nextStatus(Ticket ticket, TicketAction action, LoginUser operator) {
        TicketState state = stateMap.get(ticket.getStatus());
        if (state == null) {
            throw new BizException(ErrorCode.SYSTEM_ERROR, "未知工单状态: " + ticket.getStatus());
        }
        return state.transit(ticket, action, operator);
    }
}
