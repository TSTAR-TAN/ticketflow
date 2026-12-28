package com.ticketflow.module.sla.service;

import com.ticketflow.common.RedisKeys;
import com.ticketflow.module.sla.entity.SlaPolicy;
import com.ticketflow.module.sla.mapper.SlaPolicyMapper;
import com.ticketflow.module.sla.vo.SlaRiskTicketVO;
import com.ticketflow.module.ticket.entity.Ticket;
import com.ticketflow.module.ticket.mapper.TicketMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SlaMonitorService {

    private final StringRedisTemplate redisTemplate;
    private final TicketMapper ticketMapper;
    private final SlaPolicyMapper slaPolicyMapper;

    public List<SlaPolicy> listPolicies() {
        return slaPolicyMapper.selectList(null);
    }

    /**
     * 新工单进入 ZSet：score 为首次响应截止时间的毫秒时间戳
     */
    public void trackPendingTicket(Ticket ticket) {
        if (ticket == null || ticket.getId() == null || ticket.getFirstResponseDueAt() == null) {
            return;
        }
        try {
            double score = ticket.getFirstResponseDueAt()
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli();
            redisTemplate.opsForZSet().add(RedisKeys.SLA_PENDING_DUE_ZSET, String.valueOf(ticket.getId()), score);
        } catch (Exception e) {
            log.warn("Failed to track SLA ZSet for ticketId={}: {}", ticket.getId(), e.getMessage());
        }
    }

    /**
     * 工单被首次响应或关闭后移出待响应风险榜
     */
    public void untrackPendingTicket(Long ticketId) {
        if (ticketId == null) {
            return;
        }
        try {
            redisTemplate.opsForZSet().remove(RedisKeys.SLA_PENDING_DUE_ZSET, String.valueOf(ticketId));
        } catch (Exception e) {
            log.warn("Failed to untrack SLA ZSet for ticketId={}: {}", ticketId, e.getMessage());
        }
    }

    /**
     * 查询已超时或未来 withinMinutes 分钟内即将超时的工单 TopN
     */
    public List<SlaRiskTicketVO> listRiskTickets(int withinMinutes, int limit) {
        int safeMinutes = Math.max(1, Math.min(withinMinutes, 10080));
        int safeLimit = Math.max(1, Math.min(limit, 100));

        LocalDateTime now = LocalDateTime.now();
        double maxScore = now.plusMinutes(safeMinutes)
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli();

        Set<String> idStrings = redisTemplate.opsForZSet()
                .rangeByScore(RedisKeys.SLA_PENDING_DUE_ZSET, Double.NEGATIVE_INFINITY, maxScore, 0, safeLimit);
        if (idStrings == null || idStrings.isEmpty()) {
            return Collections.emptyList();
        }

        List<Long> ids = idStrings.stream().map(Long::valueOf).toList();
        List<Ticket> tickets = ticketMapper.selectBatchIds(ids);
        Map<Long, Ticket> ticketMap = tickets.stream()
                .collect(Collectors.toMap(Ticket::getId, Function.identity()));

        List<SlaRiskTicketVO> result = new ArrayList<>();
        for (Long id : ids) {
            Ticket t = ticketMap.get(id);
            if (t == null || t.getRespondedAt() != null) {
                // 清理脏成员
                untrackPendingTicket(id);
                continue;
            }
            long remaining = Duration.between(now, t.getFirstResponseDueAt()).toMinutes();
            result.add(SlaRiskTicketVO.builder()
                    .ticketId(t.getId())
                    .ticketNo(t.getTicketNo())
                    .title(t.getTitle())
                    .priority(t.getPriority())
                    .status(t.getStatus())
                    .firstResponseDueAt(t.getFirstResponseDueAt())
                    .remainingMinutes(remaining)
                    .overdue(remaining < 0)
                    .build());
        }
        return result;
    }
}
