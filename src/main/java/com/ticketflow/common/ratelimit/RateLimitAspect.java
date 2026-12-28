package com.ticketflow.common.ratelimit;

import com.ticketflow.common.BizException;
import com.ticketflow.common.ErrorCode;
import com.ticketflow.common.RedisKeys;
import com.ticketflow.security.LoginUserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.util.Collections;

@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class RateLimitAspect {

    /**
     * Lua 原子脚本：INCR 计数，首次创建时设置 EXPIRE，避免非原子操作导致 key 永不过期
     */
    private static final String LUA_SCRIPT = "local current = redis.call('INCR', KEYS[1]) " +
            "if tonumber(current) == 1 then " +
            "  redis.call('EXPIRE', KEYS[1], tonumber(ARGV[1])) " +
            "end " +
            "return current";

    private static final DefaultRedisScript<Long> RATE_LIMIT_SCRIPT = new DefaultRedisScript<>(LUA_SCRIPT, Long.class);

    private final StringRedisTemplate redisTemplate;

    @Around("@annotation(rateLimit)")
    public Object around(ProceedingJoinPoint joinPoint, RateLimit rateLimit) throws Throwable {
        Long userId = LoginUserContext.getUserId();
        long actorId = userId == null ? 0L : userId;
        String redisKey = RedisKeys.rateLimit(rateLimit.key(), actorId);

        Long count = redisTemplate.execute(
                RATE_LIMIT_SCRIPT,
                Collections.singletonList(redisKey),
                String.valueOf(rateLimit.windowSeconds()));

        if (count != null && count > rateLimit.max()) {
            log.warn("Rate limit exceeded: key={}, userId={}, count={}", rateLimit.key(), actorId, count);
            throw new BizException(ErrorCode.TOO_MANY_REQUESTS,
                    String.format("操作过于频繁，%d 秒内最多允许 %d 次", rateLimit.windowSeconds(), rateLimit.max()));
        }
        return joinPoint.proceed();
    }
}
