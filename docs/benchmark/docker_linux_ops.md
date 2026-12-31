# TicketFlow Docker 部署与 Linux 运维排查指南

---

## 一、Docker Compose 两种启动模式

### 模式 1：本地开发模式（仅启动 3 个中间件，Java 应用在 IDEA 里跑/Debug）
```bash
docker compose up -d
docker compose ps
```

### 模式 2：全容器一键交付模式（4 容器全起：MySQL + Redis + RabbitMQ + Spring Boot）
> 运行前先停掉 IDEA 里的本地 `TicketFlowApplication`，避免 `8080` 端口冲突！
```bash
docker compose --profile full up -d --build
docker compose --profile full ps
```
启动成功后直接访问：
- 工作台首页：`http://localhost:8080/`
- Swagger 文档：`http://localhost:8080/swagger-ui.html`
- 健康检查：`http://localhost:8080/actuator/health`
- RabbitMQ 管理台：`http://localhost:15672`（`guest / guest`）

---

## 二、Linux / 容器常用排障命令

### 1. 看容器存活状态与健康检查
```bash
docker compose --profile full ps
```

### 2. 实时追踪应用日志 & 过滤报错堆栈（对应 `tail -f` + `grep`）
```bash
docker logs -f --tail 100 ticketflow-app
docker logs ticketflow-app | grep -i -E "ERROR|WARN|MQ"
```

### 3. 进入容器 Linux Shell 演练基础命令
```bash
docker exec -it ticketflow-app sh
```
进入容器后依次练习：
```sh
# 查 Java 进程是否存活
ps -ef | grep java

# 查 8080 端口是否正常监听
netstat -tlnp 2>/dev/null || ss -tlnp 2>/dev/null

# 查内存与磁盘空间（排查 OOM 或日志打满磁盘）
free -h
df -h

# 查 CPU/进程资源占用（按 q 退出）
top

# 容器内部直接验证接口连通性（排除防火墙/宿主机映射问题）
wget -qO- http://127.0.0.1:8080/actuator/health
exit
```

### 4. 验证持久化挂载卷
```bash
docker compose --profile full down
docker compose --profile full up -d
```
由于配置了 Named Volumes（`mysql_data` / `redis_data` / `rabbitmq_data`），重启后表结构和数据完整保留！
