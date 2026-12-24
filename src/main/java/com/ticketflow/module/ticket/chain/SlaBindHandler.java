package com.ticketflow.module.ticket.chain;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ticketflow.common.BizException;
import com.ticketflow.common.ErrorCode;
import com.ticketflow.module.sla.entity.SlaPolicy;
import com.ticketflow.module.sla.mapper.SlaPolicyMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Order(2)
@Component
@RequiredArgsConstructor
public class SlaBindHandler implements TicketSubmitHandler {

    private final SlaPolicyMapper slaPolicyMapper;

    @Override
    public void handle(TicketSubmitContext context) {
        SlaPolicy policy = slaPolicyMapper.selectOne(new LambdaQueryWrapper<SlaPolicy>()
                .eq(SlaPolicy::getPriority, context.getRequest().getPriority()));
        if (policy == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "未找到对应优先级的 SLA 策略");
        }
        context.setSlaPolicy(policy);
    }
}
