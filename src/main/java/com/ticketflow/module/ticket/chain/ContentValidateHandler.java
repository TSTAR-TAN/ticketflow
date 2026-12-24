package com.ticketflow.module.ticket.chain;

import com.ticketflow.common.BizException;
import com.ticketflow.common.ErrorCode;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

@Order(1)
@Component
public class ContentValidateHandler implements TicketSubmitHandler {

    private static final List<String> FORBIDDEN_TOKENS = List.of("<script", "javascript:", "onerror=");

    @Override
    public void handle(TicketSubmitContext context) {
        String title = context.getRequest().getTitle().toLowerCase();
        String content = context.getRequest().getContent().toLowerCase();
        for (String token : FORBIDDEN_TOKENS) {
            if (title.contains(token) || content.contains(token)) {
                throw new BizException(ErrorCode.BAD_REQUEST, "工单内容包含非法字符");
            }
        }
    }
}
