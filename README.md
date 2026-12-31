# TicketFlow — 企业级工单流转与 SLA 监控平台

> 基于 **JDK 17 + Spring Boot 3 + MyBatis-Plus + MySQL 8 + Redis 7 + RabbitMQ + Docker** 构建的模块化单体 To B 工单中台，覆盖多角色 RBAC 权限隔离、状态机与设计模式解耦、10 万行级 MySQL 索引与游标深分页调优、Redis 缓存/限流/分布式锁/ZSet 实时监控、RabbitMQ 异步解耦与延迟任务闭环。

---

## 系统界面预览

| 工单工作台（游标分页 + 状态机 + 审计流水） | SLA 风险红榜（Redis ZSet 实时监控） |
| :---: | :---: |
| ![工单工作台](docs/benchmark/ui-dashboard.png) | ![SLA 风险红榜](docs/benchmark/ui-stats01.png) |

| 站内通知（RabbitMQ 异步消费 + 幂等） | 坐席绩效报表（XML 多表聚合 SQL） |
| :---: | :---: |
| ![站内通知](docs/benchmark/ui-stats02.png) | ![坐席绩效报表](docs/benchmark/ui-stats03.png) |

---

## 一、系统架构

```mermaid
flowchart TD
    UI["Web 控制台 (index.html) / Swagger OpenAPI"] --> AUTH["AuthInterceptor (JWT 验签 + ThreadLocal + @RequireRole)"]
    AUTH --> RL["@RateLimit AOP 切面 (Redis Lua 原子限流)"]
    RL --> APP["Spring Boot 3 模块化单体"]

    subgraph CORE["核心业务域"]
        APP --> TK["工单核心 (责任链校验 / 6态状态机 / 策略派单)"]
        APP --> GRAB["并发抢单协调器 (分布式锁外包事务)"]
        APP --> SLA["SLA 风险监控 (ZSet 超时榜单)"]
        APP --> STATS["绩效统计 (XML 多表聚合 SQL)"]
    end

    TK --> DB[("MySQL 8.0 (8张核心表 + 联合索引 + @Version 乐观锁)")]
    GRAB --> RD[("Redis 7 (Cache-Aside / 分布式锁 / ZSet / 限流)")]
    GRAB --> DB
    SLA --> RD
    STATS --> DB
    TK -->|"afterCommit"| MQ["RabbitMQ (异步事件 + DLX/TTL 延迟队列)"]
    MQ --> CON["手动 ACK 消费者 + t_msg_idempotent 幂等表"]
    CON --> DB
```

---

## 二、工单生命周期状态机

```mermaid
stateDiagram-v2
    [*] --> PENDING: 用户提单 (责任链校验 + SLA 绑定)
    PENDING --> IN_PROGRESS: 坐席抢单 (GRAB) / 管理员派单 (ASSIGN)
    PENDING --> ESCALATED: 首次响应超时 (RabbitMQ 延迟队列自动升级)
    IN_PROGRESS --> WAITING_CONFIRM: 坐席提交方案 (RESOLVE)
    IN_PROGRESS --> ESCALATED: 管理员升级 (ESCALATE)
    ESCALATED --> IN_PROGRESS: 坐席抢单 / 管理员派单
    ESCALATED --> WAITING_CONFIRM: 提交方案 (RESOLVE)
    WAITING_CONFIRM --> RESOLVED: 提单人确认 (CONFIRM)
    WAITING_CONFIRM --> IN_PROGRESS: 提单人打回 (REOPEN)
    WAITING_CONFIRM --> CLOSED: 逾期未确认 (RabbitMQ 延迟队列自动关单)
    RESOLVED --> CLOSED: 关闭工单 (CLOSE)
    RESOLVED --> IN_PROGRESS: 打回重开 (REOPEN)
    CLOSED --> [*]
```

---

## 三、核心技术亮点

| 维度 | 工程落地与设计要点 |
| :--- | :--- |
| **认证与双层权限** | 无状态 JWT + BCrypt 加盐哈希；`AuthInterceptor` 结合 `ThreadLocal` 透传身份并在 `afterCompletion` 清理防线程池串号；`@RequireRole` 防垂直越权 + Service 层行级/字段级过滤防水平越权（自动屏蔽坐席 `isInternal=1` 内部备注）。 |
| **四大设计模式** | • **责任链模式**：`TicketSubmitChain` 按 `@Order` 串联敏感词校验与 SLA 策略绑定。<br>• **状态模式**：`TicketStateMachine` 通过 `EnumMap` 收口 6 态流转校验，消除嵌套 `if-else`。<br>• **策略 + 工厂模式**：支持 `ROUND_ROBIN`（`AtomicInteger`）、`LEAST_LOAD`、`GROUP_MATCH`（含降级）三种派单策略，以及站内信 / Email / Webhook 多渠道通知。 |
| **MySQL 调优实战** | 规范 8 张业务表及 `(status, priority, created_at)` 等联合索引；实现 `GET /api/tickets/cursor` 游标深分页（`WHERE id < lastId`，`limit + 1` 判末页省去 `COUNT(*)`，跳过大 `TEXT` 列）；手写 `StatsMapper.xml` 多表 `LEFT JOIN` + `CASE WHEN` 聚合统计坐席 SLA 达标率。 |
| **Redis 高可用组合** | • **Cache-Aside 缓存**：工单详情缓存支持空值哨兵（`__NULL__`）防穿透、基础 TTL + 随机抖动防雪崩、写后删缓存与故障降级 DB。<br>• **自定义 AOP 限流**：`@RateLimit` + `@Around` 切面 + Lua 原子脚本（`INCR + EXPIRE`）。<br>• **SLA 实时红榜**：`ZSet` 按首次响应死线时间戳排序，毫秒级拉取超时/临近违约 TopN。<br>• **并发抢单防重**：手写 `SET NX PX` + UUID + Lua 原子解锁，**独立 `TicketGrabService` 确保锁严格包裹在 `@Transactional` 外层**，配合 MySQL `@Version` 乐观锁双重兜底。 |
| **RabbitMQ 可靠性闭环** | 事务 `afterCommit` 后置投递防脏读；`ConfirmCallback` + `ReturnsCallback` + 队列/消息持久化 + 消费者手动 `basicAck`；基于 **DLX + TTL** 实现超时未响应自动升级与逾期未确认自动关单；借助 `t_msg_idempotent(msg_id, consumer_name)` 唯一索引保证严格消费幂等。 |

---

## 四、压测与调优验证

> 复现脚本位于 `docs/sql/seed_100k.sql`、`docs/sql/explain_lab.sql` 及 `src/test/java/com/ticketflow/`。

| 验证项 | 压测规模 / 工具 | 实测结果 |
| :--- | :--- | :--- |
| **高并发抢单防重** | `ConcurrencyGrabBenchmark`（100 线程 `CountDownLatch` 瞬时并发抢同一工单） | **成功 (200)：1** / **冲突拦截 (409)：99** / **异常：0**，数据库仅生成 1 条 `GRAB` 流水（冷启动总耗时 1168 ms） |
| **RabbitMQ 延迟流转与幂等** | RabbitMQ DLX + TTL（本地演示配置 15s / 20s） | 无人响应 15s 准时升级 `ESCALATED` 并告警管理员；待确认 20s 准时自动 `CLOSED`；重复 `msgId` 被唯一键幂等拦截 |
| **10 万行 SQL 索引与深分页** | MySQL 8.0 / `seed_100k.sql` + `explain_lab.sql` | 联合索引命中 `range` 消除全表扫描；游标分页 `WHERE id < lastId` 避免大 `OFFSET` 回表（具体本地耗时可按环境复现记录） |
| **Redis 热点详情读压测** | `CacheReadBenchmark`（20 线程 × 25 请求 = 500 并发读） | 首次冷读回填缓存后全部命中 Redis（运行 `CacheReadBenchmark` 可复现本地 QPS 与 P99） |

---

## 五、快速启动

### 方式 1：Docker Compose 全栈一键启动（推荐演示）
```bash
git clone https://github.com/TSTAR-TAN/ticketflow.git
cd ticketflow
docker compose --profile full up -d --build
docker compose --profile full ps
```

### 方式 2：本地开发模式（中间件走 Docker，应用在 IDEA 运行/Debug）
```bash
# 1. 启动 MySQL 8 + Redis 7 + RabbitMQ 3.13
docker compose up -d

# 2. (可选) 导入 8 条覆盖全状态的演示数据
# 在 Navicat 中执行 docs/sql/demo_data.sql

# 3. 启动 Spring Boot (JDK 17)
mvn spring-boot:run
```

### 访问入口
- **Web 演示工作台**：`http://localhost:8080/`
- **Swagger OpenAPI 文档**：`http://localhost:8080/swagger-ui.html`
- **健康检查**：`http://localhost:8080/actuator/health`
- **RabbitMQ 管理后台**：`http://localhost:15672`（默认 `guest / guest`）
- **Docker & Linux 运维排查指南**：见 [docs/benchmark/docker_linux_ops.md](docs/benchmark/docker_linux_ops.md)

---

## 六、核心 API 速览

| 模块 | 方法与路径 | 权限 | 说明 |
| :--- | :--- | :--- | :--- |
| **认证** | `POST /api/auth/register` / `login` | 公开 | 注册（默认 `USER`）与登录签发 JWT |
| **认证** | `GET /api/auth/me` / `users/summary` | 登录 | 当前用户上下文 / 脱敏昵称映射 |
| **工单** | `POST /api/tickets` | 登录 (`@RateLimit`) | 责任链校验提单 + 绑定 SLA + 投递延迟队列 |
| **工单** | `GET /api/tickets` / `GET /api/tickets/cursor` | 登录（行级隔离） | 常规筛选分页 / 游标深分页 |
| **工单** | `GET /api/tickets/{id}` | 登录（行级隔离） | 工单详情（Redis Cache-Aside）+ 流水 + 评论 |
| **工单** | `POST /api/tickets/{id}/grab` | `AGENT / ADMIN` | 分布式锁 + 乐观锁并发抢单 |
| **工单** | `POST /api/tickets/{id}/assign` | `ADMIN` | 手动指派或策略自动派单 |
| **工单** | `POST /api/tickets/{id}/transition` | 角色归属校验 | 6 态状态机流转（`RESOLVE/CONFIRM/REOPEN/CLOSE/ESCALATE`） |
| **工单** | `POST /api/tickets/{id}/comments` | 登录 (`@RateLimit`) | 公开评论 / 坐席内部备注（终态禁评） |
| **SLA** | `GET /api/sla/risk-list` / `policies` | `AGENT / ADMIN` | Redis ZSet 风险红榜 / SLA 策略列表 |
| **通知** | `GET /api/notifications` / `/{id}/read` | 登录（本人） | 异步站内信收件箱与标记已读 |
| **报表** | `GET /api/stats/agent-performance` | `AGENT / ADMIN` | XML 多表聚合统计坐席接单量与 SLA 达标率 |

---

## 七、Roadmap（后续演进规划）
- [ ] **分布式演进**：按需将 `notify` 与 `stats` 拆分为独立服务，接入 Nacos + Gateway + Sentinel。
- [ ] **V3 AI 智能分诊扩展**：基于 Spring AI + RAG + MCP 挂载智能分类、历史相似工单回复草稿与评测闭环。
