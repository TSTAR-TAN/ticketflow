package com.ticketflow.module.ticket.dto;

import com.ticketflow.module.ticket.enums.TicketAction;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class TransitionTicketRequest {

    @NotNull(message = "流转动作不能为空")
    private TicketAction action;

    @Size(max = 255, message = "备注不能超过 255 个字符")
    private String remark;
}
