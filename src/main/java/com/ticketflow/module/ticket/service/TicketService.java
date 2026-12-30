package com.ticketflow.module.ticket.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ticketflow.common.BizException;
import com.ticketflow.common.ErrorCode;
import com.ticketflow.module.auth.entity.User;
import com.ticketflow.module.auth.mapper.UserMapper;
import com.ticketflow.module.mq.producer.TicketMqProducer;
import com.ticketflow.module.notify.enums.NotifyChannel;
import com.ticketflow.module.sla.entity.SlaPolicy;
import com.ticketflow.module.sla.service.SlaMonitorService;
import com.ticketflow.module.ticket.cache.TicketCacheService;
import com.ticketflow.module.ticket.chain.TicketSubmitChain;
import com.ticketflow.module.ticket.chain.TicketSubmitContext;
import com.ticketflow.module.ticket.dto.AddCommentRequest;
import com.ticketflow.module.ticket.dto.AssignTicketRequest;
import com.ticketflow.module.ticket.dto.CreateTicketRequest;
import com.ticketflow.module.ticket.dto.TransitionTicketRequest;
import com.ticketflow.module.ticket.entity.Ticket;
import com.ticketflow.module.ticket.entity.TicketComment;
import com.ticketflow.module.ticket.entity.TicketEvent;
import com.ticketflow.module.ticket.enums.TicketAction;
import com.ticketflow.module.ticket.enums.TicketPriority;
import com.ticketflow.module.ticket.enums.TicketStatus;
import com.ticketflow.module.ticket.mapper.TicketCommentMapper;
import com.ticketflow.module.ticket.mapper.TicketEventMapper;
import com.ticketflow.module.ticket.mapper.TicketMapper;
import com.ticketflow.module.ticket.state.TicketStateMachine;
import com.ticketflow.module.ticket.strategy.AssignStrategy;
import com.ticketflow.module.ticket.strategy.AssignStrategyFactory;
import com.ticketflow.module.ticket.strategy.AssignStrategyType;
import com.ticketflow.module.ticket.vo.CursorPageVO;
import com.ticketflow.module.ticket.vo.TicketDetailVO;
import com.ticketflow.security.LoginUser;
import com.ticketflow.security.LoginUserContext;
import com.ticketflow.security.UserRole;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@Service
@RequiredArgsConstructor
public class TicketService {

    private static final DateTimeFormatter NO_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final TicketMapper ticketMapper;
    private final TicketEventMapper ticketEventMapper;
    private final TicketCommentMapper ticketCommentMapper;
    private final UserMapper userMapper;
    private final TicketSubmitChain ticketSubmitChain;
    private final TicketStateMachine stateMachine;
    private final AssignStrategyFactory assignStrategyFactory;
    private final TicketMqProducer ticketMqProducer;
    private final TicketCacheService ticketCacheService;
    private final SlaMonitorService slaMonitorService;

    @Transactional(rollbackFor = Exception.class)
    public Ticket create(CreateTicketRequest req) {
        LoginUser operator = requireLoginUser();
        TicketSubmitContext ctx = new TicketSubmitContext(req, operator);
        ticketSubmitChain.execute(ctx);

        SlaPolicy policy = ctx.getSlaPolicy();
        LocalDateTime now = LocalDateTime.now();

        Ticket ticket = new Ticket();
        ticket.setTicketNo("TF" + now.format(NO_FMT) + ThreadLocalRandom.current().nextInt(1000, 9999));
        ticket.setTitle(req.getTitle());
        ticket.setContent(req.getContent());
        ticket.setCategoryId(req.getCategoryId() == null ? 1L : req.getCategoryId());
        ticket.setPriority(req.getPriority());
        ticket.setStatus(TicketStatus.PENDING);
        ticket.setCreatorId(operator.getUserId());
        ticket.setSlaPolicyId(policy.getId());
        ticket.setFirstResponseDueAt(now.plusMinutes(policy.getFirstResponseMinutes()));
        ticket.setResolveDueAt(now.plusMinutes(policy.getResolveMinutes()));
        ticket.setEscalated(0);
        ticket.setVersion(0);
        ticketMapper.insert(ticket);

        recordEvent(ticket.getId(), operator.getUserId(), TicketAction.CREATE, null, TicketStatus.PENDING, "创建工单");
        slaMonitorService.trackPendingTicket(ticket);
        // 事务提交后再投递延迟消息，避免消费者比数据库 COMMIT 更早读到旧数据
        runAfterCommit(() -> ticketMqProducer.sendSlaWarnDelay(ticket.getId(), ticket.getTicketNo()));
        return ticket;
    }

    public Page<Ticket> pageList(TicketStatus status, TicketPriority priority, int pageNum, int pageSize) {
        int safePageNum = Math.max(1, pageNum);
        int safePageSize = Math.max(1, Math.min(pageSize, 100));
        LoginUser operator = requireLoginUser();
        LambdaQueryWrapper<Ticket> wrapper = new LambdaQueryWrapper<>();
        if (operator.getRole() == UserRole.USER) {
            wrapper.eq(Ticket::getCreatorId, operator.getUserId());
        }
        if (status != null) {
            wrapper.eq(Ticket::getStatus, status);
        }
        if (priority != null) {
            wrapper.eq(Ticket::getPriority, priority);
        }
        wrapper.orderByDesc(Ticket::getId);
        return ticketMapper.selectPage(new Page<>(safePageNum, safePageSize), wrapper);
    }

    public CursorPageVO<Ticket> cursorList(TicketStatus status, TicketPriority priority, Long lastId, int pageSize) {
        int safePageSize = Math.max(1, Math.min(pageSize, 100));
        LoginUser operator = requireLoginUser();
        Long creatorId = operator.getRole() == UserRole.USER ? operator.getUserId() : null;

        // 多查 1 条用来判断 hasMore，避免昂贵的 SELECT COUNT(*)
        List<Ticket> rows = ticketMapper.selectByCursor(creatorId, status, priority, lastId, safePageSize + 1);
        boolean hasMore = rows.size() > safePageSize;
        List<Ticket> records = hasMore ? rows.subList(0, safePageSize) : rows;
        Long nextCursor = hasMore ? records.get(records.size() - 1).getId() : null;
        return new CursorPageVO<>(records, nextCursor, hasMore);
    }

    public TicketDetailVO detail(Long ticketId) {
        LoginUser operator = requireLoginUser();
        Ticket ticket = ticketCacheService.getOrLoad(ticketId, () -> ticketMapper.selectById(ticketId));
        if (ticket == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "工单不存在");
        }
        checkReadPermission(ticket, operator);

        List<TicketEvent> events = ticketEventMapper.selectList(new LambdaQueryWrapper<TicketEvent>()
                .eq(TicketEvent::getTicketId, ticketId)
                .orderByAsc(TicketEvent::getCreatedAt));

        LambdaQueryWrapper<TicketComment> commentWrapper = new LambdaQueryWrapper<TicketComment>()
                .eq(TicketComment::getTicketId, ticketId)
                .orderByAsc(TicketComment::getCreatedAt);
        if (operator.getRole() == UserRole.USER) {
            commentWrapper.eq(TicketComment::getIsInternal, 0);
        }
        List<TicketComment> comments = ticketCommentMapper.selectList(commentWrapper);

        return new TicketDetailVO(ticket, events, comments);
    }

    @Transactional(rollbackFor = Exception.class)
    public Ticket grab(Long ticketId) {
        LoginUser operator = requireLoginUser();
        Ticket ticket = requireTicket(ticketId);
        if (ticket.getAssigneeId() != null) {
            throw new BizException(ErrorCode.CONFLICT, "工单已被其他坐席接走");
        }

        TicketStatus fromStatus = ticket.getStatus();
        TicketStatus toStatus = stateMachine.nextStatus(ticket, TicketAction.GRAB, operator);

        ticket.setStatus(toStatus);
        ticket.setAssigneeId(operator.getUserId());
        if (ticket.getRespondedAt() == null) {
            ticket.setRespondedAt(LocalDateTime.now());
        }
        updateWithOptimisticLock(ticket);
        ticketCacheService.evict(ticket.getId());
        slaMonitorService.untrackPendingTicket(ticket.getId());

        recordEvent(ticket.getId(), operator.getUserId(), TicketAction.GRAB, fromStatus, toStatus, "坐席抢单受理");
        runAfterCommit(() -> ticketMqProducer.sendNotify(NotifyChannel.IN_APP, ticket.getCreatorId(), ticket.getId(),
                "工单已被受理", "您的工单 [" + ticket.getTicketNo() + "] 已被坐席接单处理"));
        return ticket;
    }

    @Transactional(rollbackFor = Exception.class)
    public Ticket assign(Long ticketId, AssignTicketRequest req) {
        LoginUser operator = requireLoginUser();
        Ticket ticket = requireTicket(ticketId);
        User targetAssignee = resolveTargetAssignee(ticket, req);

        TicketStatus fromStatus = ticket.getStatus();
        TicketStatus toStatus = stateMachine.nextStatus(ticket, TicketAction.ASSIGN, operator);

        ticket.setStatus(toStatus);
        ticket.setAssigneeId(targetAssignee.getId());
        if (ticket.getRespondedAt() == null) {
            ticket.setRespondedAt(LocalDateTime.now());
        }
        updateWithOptimisticLock(ticket);
        ticketCacheService.evict(ticket.getId());
        slaMonitorService.untrackPendingTicket(ticket.getId());

        String remark = req.getAssigneeId() != null
                ? "管理员手动指派给: " + targetAssignee.getNickname()
                : "策略 [" + req.getStrategyType() + "] 自动分派给: " + targetAssignee.getNickname();
        recordEvent(ticket.getId(), operator.getUserId(), TicketAction.ASSIGN, fromStatus, toStatus, remark);

        runAfterCommit(() -> {
            ticketMqProducer.sendNotify(NotifyChannel.IN_APP, targetAssignee.getId(), ticket.getId(),
                    "新工单分派通知", "您有一张新分派的工单 [" + ticket.getTicketNo() + "]：" + ticket.getTitle());
            ticketMqProducer.sendNotify(NotifyChannel.EMAIL, targetAssignee.getId(), ticket.getId(),
                    "新工单分派通知", "工单号: " + ticket.getTicketNo());
        });
        return ticket;
    }

    private User resolveTargetAssignee(Ticket ticket, AssignTicketRequest req) {
        if (req.getAssigneeId() != null) {
            User user = userMapper.selectById(req.getAssigneeId());
            if (user == null || user.getStatus() == null || user.getStatus() != 1
                    || user.getRole() == UserRole.USER) {
                throw new BizException(ErrorCode.BAD_REQUEST, "目标处理人不存在或非有效坐席");
            }
            return user;
        }
        // 自动分派候选池仅包含启用状态的一线坐席（AGENT），避免管理员被自动派单
        List<User> candidates = userMapper.selectList(new LambdaQueryWrapper<User>()
                .eq(User::getRole, UserRole.AGENT)
                .eq(User::getStatus, 1));
        if (candidates.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "当前没有可用的在线坐席");
        }
        AssignStrategyType strategyType = req.getStrategyType() == null
                ? AssignStrategyType.LEAST_LOAD
                : req.getStrategyType();
        AssignStrategy strategy = assignStrategyFactory.get(strategyType);
        return strategy.selectAssignee(ticket, candidates);
    }

    @Transactional(rollbackFor = Exception.class)
    public Ticket transition(Long ticketId, TransitionTicketRequest req) {
        LoginUser operator = requireLoginUser();
        Ticket ticket = requireTicket(ticketId);
        validateTransitionPermission(ticket, req.getAction(), operator);

        TicketStatus fromStatus = ticket.getStatus();
        TicketStatus toStatus = stateMachine.nextStatus(ticket, req.getAction(), operator);

        LocalDateTime now = LocalDateTime.now();
        ticket.setStatus(toStatus);
        if (toStatus == TicketStatus.RESOLVED) {
            ticket.setResolvedAt(now);
        } else if (toStatus == TicketStatus.CLOSED) {
            ticket.setClosedAt(now);
        } else if (toStatus == TicketStatus.ESCALATED) {
            ticket.setEscalated(1);
        }
        updateWithOptimisticLock(ticket);
        ticketCacheService.evict(ticket.getId());
        if (toStatus == TicketStatus.CLOSED) {
            slaMonitorService.untrackPendingTicket(ticket.getId());
        }

        recordEvent(ticket.getId(), operator.getUserId(), req.getAction(), fromStatus, toStatus, req.getRemark());
        sendTransitionNotification(ticket, req.getAction());
        if (toStatus == TicketStatus.WAITING_CONFIRM) {
            runAfterCommit(() -> ticketMqProducer.sendAutoCloseDelay(ticket.getId(), ticket.getTicketNo()));
        }
        return ticket;
    }

    /**
     * 系统自动触发：延迟队列到期时若工单仍处于 PENDING 且无人受理，自动升级为 ESCALATED 并告警管理员
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean autoEscalateIfPending(Long ticketId) {
        Ticket ticket = ticketMapper.selectById(ticketId);
        if (ticket == null || ticket.getStatus() != TicketStatus.PENDING || ticket.getAssigneeId() != null) {
            return false;
        }
        TicketStatus fromStatus = ticket.getStatus();
        TicketStatus toStatus = stateMachine.nextStatus(ticket, TicketAction.ESCALATE, null);
        ticket.setStatus(toStatus);
        ticket.setEscalated(1);
        int rows = ticketMapper.updateById(ticket);
        if (rows == 0) {
            return false;
        }
        ticketCacheService.evict(ticket.getId());
        recordEvent(ticket.getId(), 0L, TicketAction.ESCALATE, fromStatus, toStatus, "SLA 超时未响应，系统自动升级");

        List<User> admins = userMapper.selectList(new LambdaQueryWrapper<User>()
                .eq(User::getRole, UserRole.ADMIN)
                .eq(User::getStatus, 1));
        runAfterCommit(() -> {
            for (User admin : admins) {
                ticketMqProducer.sendNotify(NotifyChannel.IN_APP, admin.getId(), ticket.getId(),
                        "SLA 超时升级告警", "工单 [" + ticket.getTicketNo() + "] 超时无人响应，已自动升级为 ESCALATED");
            }
        });
        return true;
    }

    /**
     * 系统自动触发：延迟队列到期时若工单仍停留在 WAITING_CONFIRM，自动关单
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean autoCloseIfWaitingConfirm(Long ticketId) {
        Ticket ticket = ticketMapper.selectById(ticketId);
        if (ticket == null || ticket.getStatus() != TicketStatus.WAITING_CONFIRM) {
            return false;
        }
        TicketStatus fromStatus = ticket.getStatus();
        TicketStatus toStatus = stateMachine.nextStatus(ticket, TicketAction.CLOSE, null);
        ticket.setStatus(toStatus);
        ticket.setClosedAt(LocalDateTime.now());
        int rows = ticketMapper.updateById(ticket);
        if (rows == 0) {
            return false;
        }
        ticketCacheService.evict(ticket.getId());
        slaMonitorService.untrackPendingTicket(ticket.getId());
        recordEvent(ticket.getId(), 0L, TicketAction.CLOSE, fromStatus, toStatus, "逾期未确认，系统自动关单");
        runAfterCommit(() -> ticketMqProducer.sendNotify(NotifyChannel.IN_APP, ticket.getCreatorId(), ticket.getId(),
                "工单已自动关闭", "您的工单 [" + ticket.getTicketNo() + "] 因逾期未确认已自动关闭"));
        return true;
    }

    private void sendTransitionNotification(Ticket ticket, TicketAction action) {
        if (action == TicketAction.RESOLVE) {
            runAfterCommit(() -> ticketMqProducer.sendNotify(NotifyChannel.IN_APP, ticket.getCreatorId(), ticket.getId(),
                    "工单待确认", "您的工单 [" + ticket.getTicketNo() + "] 已处理完成，请确认结果"));
        } else if (action == TicketAction.REOPEN && ticket.getAssigneeId() != null) {
            runAfterCommit(() -> ticketMqProducer.sendNotify(NotifyChannel.IN_APP, ticket.getAssigneeId(), ticket.getId(),
                    "工单被重开", "工单 [" + ticket.getTicketNo() + "] 已被提单人打回重开，请及时跟进"));
        }
    }

    private void runAfterCommit(Runnable task) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    task.run();
                }
            });
        } else {
            task.run();
        }
    }

    public TicketComment addComment(Long ticketId, AddCommentRequest req) {
        LoginUser operator = requireLoginUser();
        Ticket ticket = requireTicket(ticketId);
        checkReadPermission(ticket, operator);
        if (ticket.getStatus() == TicketStatus.CLOSED) {
            throw new BizException(ErrorCode.CONFLICT, "已关闭工单不允许继续评论");
        }

        int isInternal = (operator.getRole() != UserRole.USER && Boolean.TRUE.equals(req.getIsInternal())) ? 1 : 0;

        TicketComment comment = new TicketComment();
        comment.setTicketId(ticketId);
        comment.setUserId(operator.getUserId());
        comment.setContent(req.getContent());
        comment.setIsInternal(isInternal);
        ticketCommentMapper.insert(comment);
        return comment;
    }

    private void updateWithOptimisticLock(Ticket ticket) {
        int rows = ticketMapper.updateById(ticket);
        if (rows == 0) {
            throw new BizException(ErrorCode.CONFLICT, "工单状态已被并发修改，请刷新重试");
        }
    }

    private void recordEvent(Long ticketId, Long operatorId, TicketAction action,
                             TicketStatus fromStatus, TicketStatus toStatus, String remark) {
        TicketEvent event = new TicketEvent();
        event.setTicketId(ticketId);
        event.setOperatorId(operatorId);
        event.setAction(action);
        event.setFromStatus(fromStatus);
        event.setToStatus(toStatus);
        event.setRemark(remark);
        ticketEventMapper.insert(event);
    }

    private Ticket requireTicket(Long ticketId) {
        Ticket ticket = ticketMapper.selectById(ticketId);
        if (ticket == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "工单不存在");
        }
        return ticket;
    }

    private void checkReadPermission(Ticket ticket, LoginUser operator) {
        if (operator.getRole() == UserRole.USER && !ticket.getCreatorId().equals(operator.getUserId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权查看他人工单");
        }
    }

    private void validateTransitionPermission(Ticket ticket, TicketAction action, LoginUser operator) {
        if (action == TicketAction.GRAB || action == TicketAction.ASSIGN) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请使用专用抢单或指派接口");
        }
        if (operator.getRole() == UserRole.ADMIN) {
            return;
        }
        boolean isCreator = ticket.getCreatorId().equals(operator.getUserId());
        boolean isAssignee = operator.getUserId().equals(ticket.getAssigneeId());

        switch (action) {
            case RESOLVE -> {
                if (!isAssignee) {
                    throw new BizException(ErrorCode.FORBIDDEN, "仅当前处理坐席可提交解决方案");
                }
            }
            case CONFIRM, REOPEN -> {
                if (!isCreator) {
                    throw new BizException(ErrorCode.FORBIDDEN, "仅提单人可执行确认或重开操作");
                }
            }
            case CLOSE -> {
                if (!isCreator) {
                    throw new BizException(ErrorCode.FORBIDDEN, "仅提单人或管理员可关闭工单");
                }
            }
            case ESCALATE -> throw new BizException(ErrorCode.FORBIDDEN, "仅管理员可手动升级工单");
            default -> throw new BizException(ErrorCode.BAD_REQUEST, "不支持的流转动作");
        }
    }

    private LoginUser requireLoginUser() {
        LoginUser user = LoginUserContext.get();
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return user;
    }
}
