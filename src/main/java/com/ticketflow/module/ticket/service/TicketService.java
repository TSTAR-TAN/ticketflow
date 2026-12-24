package com.ticketflow.module.ticket.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ticketflow.common.BizException;
import com.ticketflow.common.ErrorCode;
import com.ticketflow.module.sla.entity.SlaPolicy;
import com.ticketflow.module.ticket.chain.TicketSubmitChain;
import com.ticketflow.module.ticket.chain.TicketSubmitContext;
import com.ticketflow.module.ticket.dto.AddCommentRequest;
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
import com.ticketflow.module.ticket.vo.TicketDetailVO;
import com.ticketflow.security.LoginUser;
import com.ticketflow.security.LoginUserContext;
import com.ticketflow.security.UserRole;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    private final TicketSubmitChain ticketSubmitChain;
    private final TicketStateMachine stateMachine;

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
        return ticket;
    }

    public Page<Ticket> pageList(TicketStatus status, TicketPriority priority, int pageNum, int pageSize) {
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
        return ticketMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
    }

    public TicketDetailVO detail(Long ticketId) {
        LoginUser operator = requireLoginUser();
        Ticket ticket = requireTicket(ticketId);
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

        recordEvent(ticket.getId(), operator.getUserId(), TicketAction.GRAB, fromStatus, toStatus, "坐席抢单受理");
        return ticket;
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

        recordEvent(ticket.getId(), operator.getUserId(), req.getAction(), fromStatus, toStatus, req.getRemark());
        return ticket;
    }

    public TicketComment addComment(Long ticketId, AddCommentRequest req) {
        LoginUser operator = requireLoginUser();
        Ticket ticket = requireTicket(ticketId);
        checkReadPermission(ticket, operator);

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
