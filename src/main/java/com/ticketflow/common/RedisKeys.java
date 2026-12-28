package com.ticketflow.common;

public final class RedisKeys {

    private RedisKeys() {}

    public static final String TICKET_DETAIL_PREFIX = "ticket:detail:";
    public static final String TICKET_GRAB_LOCK_PREFIX = "ticket:lock:grab:";
    public static final String SLA_PENDING_DUE_ZSET = "sla:pending:due";
    public static final String RATE_LIMIT_PREFIX = "ratelimit:";

    public static String ticketDetail(Long ticketId) {
        return TICKET_DETAIL_PREFIX + ticketId;
    }

    public static String ticketGrabLock(Long ticketId) {
        return TICKET_GRAB_LOCK_PREFIX + ticketId;
    }

    public static String rateLimit(String bizKey, Long userId) {
        return RATE_LIMIT_PREFIX + bizKey + ":" + userId;
    }
}
