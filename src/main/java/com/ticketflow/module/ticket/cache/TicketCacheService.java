package com.ticketflow.module.ticket.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketflow.common.RedisKeys;
import com.ticketflow.module.ticket.entity.Ticket;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

@Slf4j
@Component
@RequiredArgsConstructor
public class TicketCacheService {

    private static final String NULL_SENTINEL = "__NULL__";
    private static final long BASE_TTL_SECONDS = 300L;
    private static final long NULL_TTL_SECONDS = 120L;

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    /**
     * Cache Aside 读取：带空值防穿透 + 随机 TTL 防雪崩
     */
    public Ticket getOrLoad(Long ticketId, Supplier<Ticket> dbLoader) {
        String key = RedisKeys.ticketDetail(ticketId);
        try {
            String cached = redisTemplate.opsForValue().get(key);
            if (NULL_SENTINEL.equals(cached)) {
                return null;
            }
            if (StringUtils.hasText(cached)) {
                return objectMapper.readValue(cached, Ticket.class);
            }
        } catch (Exception e) {
            log.warn("Redis read failed for {}, fallback to DB: {}", key, e.getMessage());
        }

        Ticket ticket = dbLoader.get();
        try {
            if (ticket == null) {
                // 空值缓存防穿透
                redisTemplate.opsForValue().set(key, NULL_SENTINEL, Duration.ofSeconds(NULL_TTL_SECONDS));
            } else {
                // 基础 TTL + 随机抖动防缓存雪崩
                long ttl = BASE_TTL_SECONDS + ThreadLocalRandom.current().nextLong(0, 120);
                redisTemplate.opsForValue().set(key, objectMapper.writeValueAsString(ticket), Duration.ofSeconds(ttl));
            }
        } catch (Exception e) {
            log.warn("Redis write failed for {}: {}", key, e.getMessage());
        }
        return ticket;
    }

    /**
     * Cache Aside 写后删缓存
     */
    public void evict(Long ticketId) {
        try {
            redisTemplate.delete(RedisKeys.ticketDetail(ticketId));
        } catch (Exception e) {
            log.warn("Redis evict failed for ticketId={}: {}", ticketId, e.getMessage());
        }
    }
}
