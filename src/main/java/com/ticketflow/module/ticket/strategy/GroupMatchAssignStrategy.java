package com.ticketflow.module.ticket.strategy;

import com.ticketflow.module.auth.entity.User;
import com.ticketflow.module.ticket.entity.Ticket;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class GroupMatchAssignStrategy implements AssignStrategy {

    private final LeastLoadAssignStrategy leastLoadAssignStrategy;

    @Override
    public AssignStrategyType type() {
        return AssignStrategyType.GROUP_MATCH;
    }

    @Override
    public User selectAssignee(Ticket ticket, List<User> candidates) {
        // 优先筛选与工单 categoryId 匹配的技能组坐席；若无同组坐席则降级到全量池按最少负载分配
        List<User> matched = candidates.stream()
                .filter(u -> u.getGroupId() != null && u.getGroupId().equals(ticket.getCategoryId()))
                .toList();
        List<User> pool = matched.isEmpty() ? candidates : matched;
        return leastLoadAssignStrategy.selectAssignee(ticket, pool);
    }
}
