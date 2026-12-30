package com.ticketflow.module.mq.dto;

import com.ticketflow.module.notify.enums.NotifyChannel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class NotifyMessage {
    private String msgId;
    private NotifyChannel channel;
    private Long userId;
    private Long ticketId;
    private String title;
    private String content;
}
