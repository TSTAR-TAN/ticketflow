package com.ticketflow.module.ticket.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ticketflow.module.ticket.entity.Ticket;
import com.ticketflow.module.ticket.enums.TicketPriority;
import com.ticketflow.module.ticket.enums.TicketStatus;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface TicketMapper extends BaseMapper<Ticket> {

    List<Ticket> selectByCursor(
            @Param("creatorId") Long creatorId,
            @Param("status") TicketStatus status,
            @Param("priority") TicketPriority priority,
            @Param("lastId") Long lastId,
            @Param("limit") int limit
    );
}
