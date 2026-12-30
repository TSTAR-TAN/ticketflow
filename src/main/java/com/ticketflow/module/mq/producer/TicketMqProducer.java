package com.ticketflow.module.mq.producer;

import com.ticketflow.config.RabbitMqConfig;
import com.ticketflow.module.mq.dto.NotifyMessage;
import com.ticketflow.module.mq.dto.TicketDelayMessage;
import com.ticketflow.module.notify.enums.NotifyChannel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class TicketMqProducer {

    private final RabbitTemplate rabbitTemplate;

    public void sendNotify(NotifyChannel channel, Long userId, Long ticketId, String title, String content) {
        String msgId = UUID.randomUUID().toString();
        NotifyMessage payload = new NotifyMessage(msgId, channel, userId, ticketId, title, content);
        try {
            rabbitTemplate.convertAndSend(
                    RabbitMqConfig.EVENT_EXCHANGE,
                    RabbitMqConfig.NOTIFY_ROUTING_KEY,
                    payload,
                    new CorrelationData(msgId)
            );
            log.info("[MQ Produce Notify] msgId={}, channel={}, userId={}, ticketId={}", msgId, channel, userId, ticketId);
        } catch (Exception e) {
            log.error("[MQ Produce Notify FAILED] msgId={}, error={}", msgId, e.getMessage());
        }
    }

    public void sendSlaWarnDelay(Long ticketId, String ticketNo) {
        String msgId = UUID.randomUUID().toString();
        TicketDelayMessage payload = new TicketDelayMessage(msgId, ticketId, ticketNo, "SLA_WARN");
        try {
            rabbitTemplate.convertAndSend(
                    RabbitMqConfig.DELAY_EXCHANGE,
                    RabbitMqConfig.SLA_WARN_ROUTING_KEY,
                    payload,
                    new CorrelationData(msgId)
            );
            log.info("[MQ Produce SLA Delay] msgId={}, ticketId={}, ticketNo={}", msgId, ticketId, ticketNo);
        } catch (Exception e) {
            log.error("[MQ Produce SLA Delay FAILED] msgId={}, error={}", msgId, e.getMessage());
        }
    }

    public void sendAutoCloseDelay(Long ticketId, String ticketNo) {
        String msgId = UUID.randomUUID().toString();
        TicketDelayMessage payload = new TicketDelayMessage(msgId, ticketId, ticketNo, "AUTO_CLOSE");
        try {
            rabbitTemplate.convertAndSend(
                    RabbitMqConfig.DELAY_EXCHANGE,
                    RabbitMqConfig.AUTO_CLOSE_ROUTING_KEY,
                    payload,
                    new CorrelationData(msgId)
            );
            log.info("[MQ Produce AutoClose Delay] msgId={}, ticketId={}, ticketNo={}", msgId, ticketId, ticketNo);
        } catch (Exception e) {
            log.error("[MQ Produce AutoClose Delay FAILED] msgId={}, error={}", msgId, e.getMessage());
        }
    }
}
