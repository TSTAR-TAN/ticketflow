package com.ticketflow.common.lock;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Collections;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class RedisDistributedLock {

    /**
     * Lua 原子解锁脚本：仅当锁的持有者 token 一致时才删除，防止误删其他线程的锁
     */
    private static final String UNLOCK_LUA =
            "if redis.call('GET', KEYS[1]) == ARGV[1] then " +
            "  return redis.call('DEL', KEYS[1]) " +
            "else " +
            "  return 0 " +
            "end";

    private static final DefaultRedisScript<Long> UNLOCK_SCRIPT = new DefaultRedisScript<>(UNLOCK_LUA, Long.class);

    private final StringRedisTemplate redisTemplate;

    /**
     * 尝试加锁（SET key token NX PX expireMillis）
     *
     * @return 成功返回唯一 lockToken；失败返回 null
     */
    public String tryLock(String key, long expireMillis) {
        String token = UUID.randomUUID().toString();
        Boolean acquired = redisTemplate.opsForValue()
                .setIfAbsent(key, token, Duration.ofMillis(expireMillis));
        return Boolean.TRUE.equals(acquired) ? token : null;
    }

    /**
     * 原子释放锁
     */
    public void unlock(String key, String token) {
        if (token == null) {
            return;
        }
        try {
            redisTemplate.execute(UNLOCK_SCRIPT, Collections.singletonList(key), token);
        } catch (Exception e) {
            log.warn("Failed to unlock key={}: {}", key, e.getMessage());
        }
    }
}
