package com.ticketflow.module.ticket.strategy;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ticketflow.module.auth.entity.User;
import com.ticketflow.module.ticket.entity.Ticket;
import com.ticketflow.module.ticket.enums.TicketStatus;
import com.ticketflow.module.ticket.mapper.TicketMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

@Component
@RequiredArgsConstructor
public class LeastLoadAssignStrategy implements AssignStrategy {

    private final TicketMapper ticketMapper;

    @Override
    public AssignStrategyType type() {
        return AssignStrategyType.LEAST_LOAD;
    }

    @Override
    public User selectAssignee(Ticket ticket, List<User> candidates) {
        return candidates.stream()
                .min(Comparator.comparingLong(this::countActiveTickets))
                .orElse(candidates.get(0));
    }

    protected long countActiveTickets(User agent) {
        return ticketMapper.selectCount(new LambdaQueryWrapper<Ticket>()
                .eq(Ticket::getAssigneeId, agent.getId())
                .in(Ticket::getStatus, TicketStatus.IN_PROGRESS, TicketStatus.ESCALATED));
    }
}
