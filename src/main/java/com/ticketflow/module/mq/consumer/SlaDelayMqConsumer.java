package com.ticketflow.module.mq.consumer;

import com.rabbitmq.client.Channel;
import com.ticketflow.config.RabbitMqConfig;
import com.ticketflow.module.mq.dto.TicketDelayMessage;
import com.ticketflow.module.mq.service.IdempotentService;
import com.ticketflow.module.ticket.service.TicketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Slf4j
@Component
@RequiredArgsConstructor
public class SlaDelayMqConsumer {

    private static final String SLA_WARN_CONSUMER = "sla-warn-consumer";
    private static final String AUTO_CLOSE_CONSUMER = "auto-close-consumer";

    private final IdempotentService idempotentService;
    private final TicketService ticketService;

    @RabbitListener(queues = RabbitMqConfig.SLA_WARN_QUEUE)
    public void onSlaWarnExpired(TicketDelayMessage payload, Channel channel, Message rawMessage) throws IOException {
        long deliveryTag = rawMessage.getMessageProperties().getDeliveryTag();
        try {
            if (!idempotentService.tryAcquire(payload.getMsgId(), SLA_WARN_CONSUMER)) {
                channel.basicAck(deliveryTag, false);
                return;
            }
            boolean escalated = ticketService.autoEscalateIfPending(payload.getTicketId());
            log.info("[MQ SLA Delay Expired] msgId={}, ticketId={}, escalated={}",
                    payload.getMsgId(), payload.getTicketId(), escalated);
            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            log.error("[MQ SLA Delay ERROR] msgId={}, ticketId={}, error={}",
                    payload.getMsgId(), payload.getTicketId(), e.getMessage(), e);
            channel.basicNack(deliveryTag, false, false);
        }
    }

    @RabbitListener(queues = RabbitMqConfig.AUTO_CLOSE_QUEUE)
    public void onAutoCloseExpired(TicketDelayMessage payload, Channel channel, Message rawMessage) throws IOException {
        long deliveryTag = rawMessage.getMessageProperties().getDeliveryTag();
        try {
            if (!idempotentService.tryAcquire(payload.getMsgId(), AUTO_CLOSE_CONSUMER)) {
                channel.basicAck(deliveryTag, false);
                return;
            }
            boolean closed = ticketService.autoCloseIfWaitingConfirm(payload.getTicketId());
            log.info("[MQ AutoClose Delay Expired] msgId={}, ticketId={}, closed={}",
                    payload.getMsgId(), payload.getTicketId(), closed);
            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            log.error("[MQ AutoClose Delay ERROR] msgId={}, ticketId={}, error={}",
                    payload.getMsgId(), payload.getTicketId(), e.getMessage(), e);
            channel.basicNack(deliveryTag, false, false);
        }
    }
}
