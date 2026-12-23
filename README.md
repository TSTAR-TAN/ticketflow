# TicketFlow — 企业级工单流转与 SLA 监控平台

基于 **JDK 17 + Spring Boot 3 + MyBatis-Plus + MySQL 8 + Redis 7 + RabbitMQ + Docker** 构建的模块化单体工单平台，用于系统化实践 Java 后端核心能力（设计模式、SQL 索引调优、缓存与并发控制、MQ 可靠性与延迟队列、工程化交付），并预留 **Spring AI + RAG + MCP**（V3 智能分诊助手）扩展点。

## 快速启动（Day 1）

### 1. 启动基础设施（MySQL / Redis / RabbitMQ）
```bash
docker compose up -d
docker compose ps
```
- MySQL：`localhost:3306`（账号 `root` / 密码 `root123456`，首次启动自动执行 `docs/sql/init.sql`）
- Redis：`localhost:6379`
- RabbitMQ 管理台：`http://localhost:15672`（账号 `guest` / 密码 `guest`）

### 2. 启动 Spring Boot 应用
用 IntelliJ IDEA 打开本项目（确认 Project SDK 为 **JDK 17**），运行 `TicketFlowApplication`，或执行：
```bash
mvn spring-boot:run
```

### 3. 冒烟验证
- 冒烟接口：`http://localhost:8080/api/ping`
- Swagger 文档：`http://localhost:8080/swagger-ui.html`
- 健康检查：`http://localhost:8080/actuator/health`

## 分支规范
- `main`：稳定可运行主干
- `feat/*`：按模块开发（如 `feat/auth`、`feat/ticket-state`、`feat/redis-mq`）
- Commit 前缀：`feat:`、`fix:`、`perf:`、`refactor:`、`docs:`

## 10 天开发路线 Checklist
- [x] **Day 1**：工程脚手架、`docker-compose.yml`、`init.sql`、统一响应与全局异常处理
- [ ] **Day 2**：JWT 登录、拦截器、RBAC 权限（USER / AGENT / ADMIN）
- [ ] **Day 3**：工单 CRUD、审计流水、**状态模式**状态机、**责任链**提单校验
- [ ] **Day 4**：**策略 + 工厂模式**（分派/通知策略）、统计报表 SQL
- [ ] **Day 5**：灌 10~20 万条测试数据，完成 3 组 `EXPLAIN` 索引与深分页优化
- [ ] **Day 6**：Redis 热点缓存、防穿透/击穿、限流、`ZSet` SLA 超时榜单
- [ ] **Day 7**：并发抢单（分布式锁 + 乐观锁）与 JMeter 100 并发压测
- [ ] **Day 8**：RabbitMQ 异步通知 + DLX/TTL 延迟队列 + Confirm/ACK/幂等表
- [ ] **Day 9**：打包 `Dockerfile` 进 Compose 一键部署 + 全链路压测报告 + Linux 排障演练
- [ ] **Day 10**：完善 README 架构图与真实压测指标，定向更新简历
