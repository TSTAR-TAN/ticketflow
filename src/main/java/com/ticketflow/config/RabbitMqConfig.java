package com.ticketflow.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Slf4j
@Configuration
public class RabbitMqConfig {

    // 1. 业务异步通知交换机与队列
    public static final String EVENT_EXCHANGE = "ticket.event.exchange";
    public static final String NOTIFY_QUEUE = "ticket.notify.queue";
    public static final String NOTIFY_ROUTING_KEY = "ticket.notify";

    // 2. 延迟交换机与无人消费的 TTL 延迟队列
    public static final String DELAY_EXCHANGE = "ticket.delay.exchange";
    public static final String SLA_WARN_DELAY_QUEUE = "ticket.sla.warn.delay.queue";
    public static final String AUTO_CLOSE_DELAY_QUEUE = "ticket.auto.close.delay.queue";

    // 3. 死信交换机（DLX）与实际消费的到期队列
    public static final String DLX_EXCHANGE = "ticket.dlx.exchange";
    public static final String SLA_WARN_QUEUE = "ticket.sla.warn.queue";
    public static final String AUTO_CLOSE_QUEUE = "ticket.auto.close.queue";
    public static final String SLA_WARN_ROUTING_KEY = "sla.warn";
    public static final String AUTO_CLOSE_ROUTING_KEY = "auto.close";

    @Value("${ticketflow.mq.sla-warn-delay-ms:15000}")
    private long slaWarnDelayMs;

    @Value("${ticketflow.mq.auto-close-delay-ms:20000}")
    private long autoCloseDelayMs;

    @Bean
    public MessageConverter jacksonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory, MessageConverter messageConverter) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(messageConverter);
        template.setMandatory(true);
        // Publisher Confirm：消息到达交换机确认回调
        template.setConfirmCallback((correlationData, ack, cause) -> {
            String id = correlationData == null ? "unknown" : correlationData.getId();
            if (!ack) {
                log.error("[MQ Confirm FAILED] msgId={}, cause={}", id, cause);
            } else {
                log.debug("[MQ Confirm OK] msgId={}", id);
            }
        });
        // Publisher Returns：交换机无法路由到队列时的退回回调
        template.setReturnsCallback(returned ->
                log.error("[MQ Return] exchange={}, routingKey={}, replyText={}, body={}",
                        returned.getExchange(), returned.getRoutingKey(),
                        returned.getReplyText(), new String(returned.getMessage().getBody())));
        return template;
    }

    // ---------- 异步通知拓扑 ----------
    @Bean
    public TopicExchange ticketEventExchange() {
        return ExchangeBuilder.topicExchange(EVENT_EXCHANGE).durable(true).build();
    }

    @Bean
    public Queue ticketNotifyQueue() {
        return QueueBuilder.durable(NOTIFY_QUEUE).build();
    }

    @Bean
    public Binding notifyBinding() {
        return BindingBuilder.bind(ticketNotifyQueue()).to(ticketEventExchange()).with(NOTIFY_ROUTING_KEY);
    }

    // ---------- 延迟队列 + 死信交换机（DLX + TTL）拓扑 ----------
    @Bean
    public DirectExchange ticketDelayExchange() {
        return ExchangeBuilder.directExchange(DELAY_EXCHANGE).durable(true).build();
    }

    @Bean
    public DirectExchange ticketDlxExchange() {
        return ExchangeBuilder.directExchange(DLX_EXCHANGE).durable(true).build();
    }

    @Bean
    public Queue slaWarnDelayQueue() {
        return QueueBuilder.durable(SLA_WARN_DELAY_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", SLA_WARN_ROUTING_KEY)
                .withArgument("x-message-ttl", slaWarnDelayMs)
                .build();
    }

    @Bean
    public Queue autoCloseDelayQueue() {
        return QueueBuilder.durable(AUTO_CLOSE_DELAY_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", AUTO_CLOSE_ROUTING_KEY)
                .withArgument("x-message-ttl", autoCloseDelayMs)
                .build();
    }

    @Bean
    public Queue slaWarnQueue() {
        return QueueBuilder.durable(SLA_WARN_QUEUE).build();
    }

    @Bean
    public Queue autoCloseQueue() {
        return QueueBuilder.durable(AUTO_CLOSE_QUEUE).build();
    }

    @Bean
    public Binding slaWarnDelayBinding() {
        return BindingBuilder.bind(slaWarnDelayQueue()).to(ticketDelayExchange()).with(SLA_WARN_ROUTING_KEY);
    }

    @Bean
    public Binding autoCloseDelayBinding() {
        return BindingBuilder.bind(autoCloseDelayQueue()).to(ticketDelayExchange()).with(AUTO_CLOSE_ROUTING_KEY);
    }

    @Bean
    public Binding slaWarnDlxBinding() {
        return BindingBuilder.bind(slaWarnQueue()).to(ticketDlxExchange()).with(SLA_WARN_ROUTING_KEY);
    }

    @Bean
    public Binding autoCloseDlxBinding() {
        return BindingBuilder.bind(autoCloseQueue()).to(ticketDlxExchange()).with(AUTO_CLOSE_ROUTING_KEY);
    }
}
