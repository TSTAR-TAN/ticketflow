package com.ticketflow.module.ticket.dto;

import com.ticketflow.module.ticket.enums.TicketPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateTicketRequest {

    @NotBlank(message = "工单标题不能为空")
    @Size(max = 128, message = "工单标题不能超过 128 个字符")
    private String title;

    @NotBlank(message = "工单内容不能为空")
    @Size(max = 4000, message = "工单内容不能超过 4000 个字符")
    private String content;

    private Long categoryId = 1L;

    @NotNull(message = "优先级不能为空")
    private TicketPriority priority;
}
