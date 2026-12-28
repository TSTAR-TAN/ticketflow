package com.ticketflow.module.sla.controller;

import com.ticketflow.common.Result;
import com.ticketflow.module.sla.entity.SlaPolicy;
import com.ticketflow.module.sla.service.SlaMonitorService;
import com.ticketflow.module.sla.vo.SlaRiskTicketVO;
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

@Tag(name = "SLA 监控与策略")
@RestController
@RequestMapping("/api/sla")
@RequiredArgsConstructor
public class SlaController {

    private final SlaMonitorService slaMonitorService;

    @Operation(summary = "查询全部 SLA 策略配置")
    @GetMapping("/policies")
    public Result<List<SlaPolicy>> policies() {
        return Result.ok(slaMonitorService.listPolicies());
    }

    @Operation(summary = "基于 Redis ZSet 查询已超时/即将超时工单风险榜")
    @RequireRole({UserRole.AGENT, UserRole.ADMIN})
    @GetMapping("/risk-list")
    public Result<List<SlaRiskTicketVO>> riskList(
            @RequestParam(defaultValue = "120") int withinMinutes,
            @RequestParam(defaultValue = "20") int limit) {
        return Result.ok(slaMonitorService.listRiskTickets(withinMinutes, limit));
    }
}
