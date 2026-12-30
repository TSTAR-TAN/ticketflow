package com.ticketflow.module.mq.service;

import com.ticketflow.module.mq.entity.MsgIdempotent;
import com.ticketflow.module.mq.mapper.MsgIdempotentMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class IdempotentService {

    private final MsgIdempotentMapper msgIdempotentMapper;

    /**
     * 利用 t_msg_idempotent 表唯一索引 (msg_id, consumer_name) 实现消费幂等校验
     *
     * @return true 表示首次消费允许继续；false 表示重复消息应直接跳过
     */
    public boolean tryAcquire(String msgId, String consumerName) {
        MsgIdempotent record = new MsgIdempotent();
        record.setMsgId(msgId);
        record.setConsumerName(consumerName);
        record.setStatus("DONE");
        try {
            msgIdempotentMapper.insert(record);
            return true;
        } catch (DuplicateKeyException e) {
            log.warn("[MQ Idempotent] Duplicate message skipped: msgId={}, consumer={}", msgId, consumerName);
            return false;
        }
    }
}
