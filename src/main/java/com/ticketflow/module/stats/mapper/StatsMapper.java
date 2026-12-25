package com.ticketflow.module.stats.mapper;

import com.ticketflow.module.stats.vo.AgentStatsVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface StatsMapper {

    List<AgentStatsVO> selectAgentPerformance(@Param("days") int days);
}
