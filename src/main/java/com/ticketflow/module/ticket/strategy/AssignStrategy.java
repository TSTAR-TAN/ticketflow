package com.ticketflow.module.ticket.strategy;

import com.ticketflow.module.auth.entity.User;
import com.ticketflow.module.ticket.entity.Ticket;

import java.util.List;

public interface AssignStrategy {

    AssignStrategyType type();

    User selectAssignee(Ticket ticket, List<User> candidates);
}
