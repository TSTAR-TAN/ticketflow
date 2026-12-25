package com.ticketflow.module.ticket.strategy;

import com.ticketflow.module.auth.entity.User;
import com.ticketflow.module.ticket.entity.Ticket;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class RoundRobinAssignStrategy implements AssignStrategy {

    private final AtomicInteger counter = new AtomicInteger(0);

    @Override
    public AssignStrategyType type() {
        return AssignStrategyType.ROUND_ROBIN;
    }

    @Override
    public User selectAssignee(Ticket ticket, List<User> candidates) {
        int index = Math.floorMod(counter.getAndIncrement(), candidates.size());
        return candidates.get(index);
    }
}
