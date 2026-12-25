package com.ticketflow.module.stats.service;

import com.ticketflow.module.stats.mapper.StatsMapper;
import com.ticketflow.module.stats.vo.AgentStatsVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class StatsService {

    private final StatsMapper statsMapper;

    public List<AgentStatsVO> agentPerformance(int days) {
        int safeDays = Math.max(1, Math.min(days, 365));
        return statsMapper.selectAgentPerformance(safeDays);
    }
}
