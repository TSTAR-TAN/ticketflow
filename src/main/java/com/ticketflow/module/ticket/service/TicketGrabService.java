package com.ticketflow.module.ticket.service;

import com.ticketflow.common.BizException;
import com.ticketflow.common.ErrorCode;
import com.ticketflow.common.RedisKeys;
import com.ticketflow.common.lock.RedisDistributedLock;
import com.ticketflow.module.ticket.entity.Ticket;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 并发抢单协调服务：
 * 故意拆出独立 Bean，确保 Redis 分布式锁严格包裹在 @Transactional 事务外层：
 * 加锁 -> 执行并提交事务(含 MySQL 乐观锁 @Version 兜底) -> 释放锁
 * 避免“锁已释放但事务尚未提交”导致下一线程读到旧状态，也避免同类自调用导致 @Transactional 失效。
 */
@Service
@RequiredArgsConstructor
public class TicketGrabService {

    private static final long LOCK_EXPIRE_MILLIS = 5000L;

    private final RedisDistributedLock distributedLock;
    private final TicketService ticketService;

    public Ticket grabWithLock(Long ticketId) {
        String lockKey = RedisKeys.ticketGrabLock(ticketId);
        String token = distributedLock.tryLock(lockKey, LOCK_EXPIRE_MILLIS);
        if (token == null) {
            throw new BizException(ErrorCode.CONFLICT, "当前抢单人数过多，请稍后重试");
        }
        try {
            return ticketService.grab(ticketId);
        } finally {
            distributedLock.unlock(lockKey, token);
        }
    }
}
