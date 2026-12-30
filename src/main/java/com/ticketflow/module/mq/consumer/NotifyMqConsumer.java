package com.ticketflow.module.mq.consumer;

import com.rabbitmq.client.Channel;
import com.ticketflow.config.RabbitMqConfig;
import com.ticketflow.module.mq.dto.NotifyMessage;
import com.ticketflow.module.mq.service.IdempotentService;
import com.ticketflow.module.notify.strategy.NotifyStrategyFactory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotifyMqConsumer {

    private static final String CONSUMER_NAME = "notify-consumer";

    private final IdempotentService idempotentService;
    private final NotifyStrategyFactory notifyStrategyFactory;

    @RabbitListener(queues = RabbitMqConfig.NOTIFY_QUEUE)
    public void onNotify(NotifyMessage payload, Channel channel, Message rawMessage) throws IOException {
        long deliveryTag = rawMessage.getMessageProperties().getDeliveryTag();
        try {
            if (!idempotentService.tryAcquire(payload.getMsgId(), CONSUMER_NAME)) {
                channel.basicAck(deliveryTag, false);
                return;
            }
            notifyStrategyFactory.send(
                    payload.getChannel(),
                    payload.getUserId(),
                    payload.getTicketId(),
                    payload.getTitle(),
                    payload.getContent()
            );
            channel.basicAck(deliveryTag, false);
            log.info("[MQ Consume Notify OK] msgId={}, userId={}", payload.getMsgId(), payload.getUserId());
        } catch (Exception e) {
            log.error("[MQ Consume Notify ERROR] msgId={}, error={}", payload.getMsgId(), e.getMessage(), e);
            // requeue=false 防止毒丸消息无限重回队列打爆消费者
            channel.basicNack(deliveryTag, false, false);
        }
    }
}
