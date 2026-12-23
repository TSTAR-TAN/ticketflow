-- TicketFlow 数据库初始化脚本 (MySQL 8.0)
-- 启动 docker compose up -d mysql 时会自动执行

CREATE DATABASE IF NOT EXISTS ticketflow
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE ticketflow;

-- 1. 技能组 / 部门表
CREATE TABLE IF NOT EXISTS t_group (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(64)  NOT NULL COMMENT '技能组名称',
    code        VARCHAR(32)  NOT NULL COMMENT '技能组编码',
    parent_id   BIGINT       NOT NULL DEFAULT 0 COMMENT '父级ID，0表示顶级',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_group_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='部门/技能组表';

-- 2. 用户表
CREATE TABLE IF NOT EXISTS t_user (
    id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    username      VARCHAR(64)  NOT NULL COMMENT '登录账号',
    password_hash VARCHAR(128) NOT NULL COMMENT 'BCrypt 加密密码',
    nickname      VARCHAR(64)  NOT NULL COMMENT '显示昵称',
    role          VARCHAR(16)  NOT NULL COMMENT 'USER / AGENT / ADMIN',
    group_id      BIGINT       DEFAULT NULL COMMENT '所属技能组ID',
    max_load      INT          NOT NULL DEFAULT 20 COMMENT '坐席最大并发在办数',
    status        TINYINT      NOT NULL DEFAULT 1 COMMENT '1启用 0禁用',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_username (username),
    KEY idx_role_group (role, group_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- 3. SLA 策略表
CREATE TABLE IF NOT EXISTS t_sla_policy (
    id                     BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    priority               VARCHAR(16) NOT NULL COMMENT 'P0 / P1 / P2 / P3',
    first_response_minutes INT         NOT NULL COMMENT '首次响应时限(分钟)',
    resolve_minutes        INT         NOT NULL COMMENT '解决时限(分钟)',
    warn_before_minutes    INT         NOT NULL COMMENT '到期前多少分钟预警',
    created_at             DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at             DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_priority (priority)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='SLA 策略表';

-- 4. 工单主表
CREATE TABLE IF NOT EXISTS t_ticket (
    id                    BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    ticket_no             VARCHAR(32)  NOT NULL COMMENT '业务工单号，如 TF202612220001',
    title                 VARCHAR(128) NOT NULL COMMENT '工单标题',
    content               TEXT         NOT NULL COMMENT '工单描述',
    category_id           BIGINT       NOT NULL DEFAULT 0 COMMENT '分类ID/技能组ID',
    priority              VARCHAR(16)  NOT NULL DEFAULT 'P2' COMMENT 'P0 / P1 / P2 / P3',
    status                VARCHAR(32)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/IN_PROGRESS/WAITING_CONFIRM/ESCALATED/RESOLVED/CLOSED',
    creator_id            BIGINT       NOT NULL COMMENT '提单人ID',
    assignee_id           BIGINT       DEFAULT NULL COMMENT '处理人ID',
    sla_policy_id         BIGINT       NOT NULL COMMENT '关联SLA策略ID',
    first_response_due_at DATETIME     NOT NULL COMMENT '首次响应截止时间',
    resolve_due_at        DATETIME     NOT NULL COMMENT '解决截止时间',
    responded_at          DATETIME     DEFAULT NULL COMMENT '实际首次响应时间',
    resolved_at           DATETIME     DEFAULT NULL COMMENT '实际解决时间',
    closed_at             DATETIME     DEFAULT NULL COMMENT '实际关闭时间',
    escalated             TINYINT      NOT NULL DEFAULT 0 COMMENT '是否已超时升级: 0否 1是',
    version               INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    is_deleted            TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除: 0正常 1删除',
    created_at            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_ticket_no (ticket_no),
    -- 复合筛选高频联合索引（Day 5 做 EXPLAIN 实验重点验证）
    KEY idx_status_priority_created (status, priority, created_at),
    KEY idx_assignee_status_created (assignee_id, status, created_at),
    KEY idx_creator_created (creator_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='工单主表';

-- 5. 工单流转审计流水表
CREATE TABLE IF NOT EXISTS t_ticket_event (
    id           BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    ticket_id    BIGINT       NOT NULL COMMENT '工单ID',
    operator_id  BIGINT       NOT NULL COMMENT '操作人ID (0表示系统)',
    action       VARCHAR(32)  NOT NULL COMMENT 'CREATE/GRAB/ASSIGN/RESOLVE/REOPEN/ESCALATE/CLOSE',
    from_status  VARCHAR(32)  DEFAULT NULL COMMENT '变更前状态',
    to_status    VARCHAR(32)  NOT NULL COMMENT '变更后状态',
    remark       VARCHAR(255) DEFAULT NULL COMMENT '备注说明',
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_ticket_created (ticket_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='工单流转审计流水表';

-- 6. 工单评论表
CREATE TABLE IF NOT EXISTS t_ticket_comment (
    id          BIGINT   NOT NULL AUTO_INCREMENT PRIMARY KEY,
    ticket_id   BIGINT   NOT NULL COMMENT '工单ID',
    user_id     BIGINT   NOT NULL COMMENT '评论人ID',
    content     TEXT     NOT NULL COMMENT '评论内容',
    is_internal TINYINT  NOT NULL DEFAULT 0 COMMENT '是否仅坐席内部可见',
    created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_ticket_created (ticket_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='工单评论表';

-- 7. 站内信通知表
CREATE TABLE IF NOT EXISTS t_notification (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT       NOT NULL COMMENT '接收人ID',
    ticket_id   BIGINT       DEFAULT NULL COMMENT '关联工单ID',
    channel     VARCHAR(16)  NOT NULL DEFAULT 'IN_APP' COMMENT 'IN_APP / EMAIL / WEBHOOK',
    title       VARCHAR(128) NOT NULL COMMENT '通知标题',
    content     VARCHAR(512) NOT NULL COMMENT '通知内容',
    is_read     TINYINT      NOT NULL DEFAULT 0 COMMENT '0未读 1已读',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_user_read_created (user_id, is_read, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='站内信通知表';

-- 8. MQ 消费幂等记录表
CREATE TABLE IF NOT EXISTS t_msg_idempotent (
    id            BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    msg_id        VARCHAR(64) NOT NULL COMMENT '生产者全局唯一消息ID',
    consumer_name VARCHAR(64) NOT NULL COMMENT '消费者名称',
    status        VARCHAR(16) NOT NULL DEFAULT 'DONE' COMMENT 'PROCESSING / DONE',
    created_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_msg_consumer (msg_id, consumer_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='MQ消费幂等表';

-- 基础种子数据：技能组
INSERT IGNORE INTO t_group (id, name, code, parent_id) VALUES
  (1, '基础架构与运维', 'INFRA', 0),
  (2, '支付与账务', 'PAYMENT', 0),
  (3, '通用客服支持', 'SUPPORT', 0);

-- 基础种子数据：SLA 策略
INSERT IGNORE INTO t_sla_policy (priority, first_response_minutes, resolve_minutes, warn_before_minutes) VALUES
  ('P0', 15,  120,  30),
  ('P1', 60,  480,  60),
  ('P2', 240, 1440, 120),
  ('P3', 480, 2880, 240);
