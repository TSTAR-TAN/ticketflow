package com.ticketflow.module.stats.controller;

import com.ticketflow.common.Result;
import com.ticketflow.module.stats.service.StatsService;
import com.ticketflow.module.stats.vo.AgentStatsVO;
import com.ticketflow.security.RequireRole;
import com.ticketflow.security.UserRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "统计报表")
@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
public class StatsController {

    private final StatsService statsService;

    @Operation(summary = "坐席绩效与 SLA 达标率统计（手写 XML 聚合 SQL）")
    @RequireRole({UserRole.AGENT, UserRole.ADMIN})
    @GetMapping("/agent-performance")
    public Result<List<AgentStatsVO>> agentPerformance(@RequestParam(defaultValue = "30") int days) {
        return Result.ok(statsService.agentPerformance(days));
    }
}
