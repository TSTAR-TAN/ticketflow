package com.ticketflow.module.ticket.controller;

import com.ticketflow.common.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Map;

@Tag(name = "系统检查")
@RestController
@RequestMapping("/api")
public class HealthPingController {

    @Operation(summary = "Day 1 冒烟测试接口")
    @GetMapping("/ping")
    public Result<Map<String, Object>> ping() {
        return Result.ok(Map.of(
                "service", "ticketflow",
                "status", "UP",
                "time", LocalDateTime.now().toString()
        ));
    }
}
