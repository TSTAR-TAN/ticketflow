package com.ticketflow.module.ticket.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ticketflow.common.Result;
import com.ticketflow.common.ratelimit.RateLimit;
import com.ticketflow.module.ticket.dto.AddCommentRequest;
import com.ticketflow.module.ticket.dto.AssignTicketRequest;
import com.ticketflow.module.ticket.dto.CreateTicketRequest;
import com.ticketflow.module.ticket.dto.TransitionTicketRequest;
import com.ticketflow.module.ticket.entity.Ticket;
import com.ticketflow.module.ticket.entity.TicketComment;
import com.ticketflow.module.ticket.enums.TicketPriority;
import com.ticketflow.module.ticket.enums.TicketStatus;
import com.ticketflow.module.ticket.service.TicketGrabService;
import com.ticketflow.module.ticket.service.TicketService;
import com.ticketflow.module.ticket.vo.CursorPageVO;
import com.ticketflow.module.ticket.vo.TicketDetailVO;
import com.ticketflow.security.RequireRole;
import com.ticketflow.security.UserRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@Tag(name = "工单核心管理")
@RestController
@RequestMapping("/api/tickets")
@RequiredArgsConstructor
public class TicketController {

    private final TicketService ticketService;
    private final TicketGrabService ticketGrabService;

    @Operation(summary = "提交新工单（触发责任链校验与 SLA 绑定）")
    @RateLimit(key = "ticket:create", max = 10, windowSeconds = 60)
    @PostMapping
    public Result<Ticket> create(@Valid @RequestBody CreateTicketRequest req) {
        return Result.ok(ticketService.create(req));
    }

    @Operation(summary = "分页查询工单列表")
    @GetMapping
    public Result<Page<Ticket>> list(
            @RequestParam(required = false) TicketStatus status,
            @RequestParam(required = false) TicketPriority priority,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        return Result.ok(ticketService.pageList(status, priority, pageNum, pageSize));
    }

    @Operation(summary = "游标深分页查询工单列表（避免 OFFSET 深分页扫描）")
    @GetMapping("/cursor")
    public Result<CursorPageVO<Ticket>> cursorList(
            @RequestParam(required = false) TicketStatus status,
            @RequestParam(required = false) TicketPriority priority,
            @RequestParam(required = false) Long lastId,
            @RequestParam(defaultValue = "20") int pageSize) {
        return Result.ok(ticketService.cursorList(status, priority, lastId, pageSize));
    }

    @Operation(summary = "查询工单详情（含审计流水与评论）")
    @GetMapping("/{id}")
    public Result<TicketDetailVO> detail(@PathVariable Long id) {
        return Result.ok(ticketService.detail(id));
    }

    @Operation(summary = "坐席抢单受理（Redis 分布式锁 + MySQL 乐观锁双重防重）")
    @RequireRole({UserRole.AGENT, UserRole.ADMIN})
    @PostMapping("/{id}/grab")
    public Result<Ticket> grab(@PathVariable Long id) {
        return Result.ok(ticketGrabService.grabWithLock(id));
    }

    @Operation(summary = "管理员指派或策略自动分派工单")
    @RequireRole(UserRole.ADMIN)
    @PostMapping("/{id}/assign")
    public Result<Ticket> assign(
            @PathVariable Long id,
            @RequestBody(required = false) AssignTicketRequest req) {
        return Result.ok(ticketService.assign(id, req == null ? new AssignTicketRequest() : req));
    }

    @Operation(summary = "工单状态流转（RESOLVE / CONFIRM / REOPEN / CLOSE / ESCALATE）")
    @PostMapping("/{id}/transition")
    public Result<Ticket> transition(
            @PathVariable Long id,
            @Valid @RequestBody TransitionTicketRequest req) {
        return Result.ok(ticketService.transition(id, req));
    }

    @Operation(summary = "添加工单评论/内部备注")
    @RateLimit(key = "ticket:comment", max = 20, windowSeconds = 60)
    @PostMapping("/{id}/comments")
    public Result<TicketComment> addComment(
            @PathVariable Long id,
            @Valid @RequestBody AddCommentRequest req) {
        return Result.ok(ticketService.addComment(id, req));
    }
}
