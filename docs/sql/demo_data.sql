-- =====================================================================
-- TicketFlow 一键演示数据初始化脚本
-- 用途：清理 10 万条压测脏数据，写入 8 条真实 To B 企业工单 + 审计流水 + 评论 + 通知
-- 说明：不删除 t_user / t_group / t_sla_policy，保留你现有的登录账号和密码！
-- 执行完本脚本后，建议在 Redis Desktop Manager 控制台执行一句 FLUSHDB 清空旧缓存。
-- =====================================================================

USE ticketflow;

-- 1. 清空压测残留与历史测试记录（保留用户、技能组和 SLA 策略）
TRUNCATE TABLE t_ticket_comment;
TRUNCATE TABLE t_ticket_event;
TRUNCATE TABLE t_notification;
TRUNCATE TABLE t_msg_idempotent;
TRUNCATE TABLE t_ticket;

-- 2. 自动读取你库里现有的 USER / AGENT / ADMIN 账号 ID（查不到时兜底用 1）
SET @uid_user  = COALESCE((SELECT id FROM t_user WHERE role = 'USER'  AND status = 1 ORDER BY id LIMIT 1), 1);
SET @uid_agent = COALESCE((SELECT id FROM t_user WHERE role = 'AGENT' AND status = 1 ORDER BY id LIMIT 1), 1);
SET @uid_admin = COALESCE((SELECT id FROM t_user WHERE role = 'ADMIN' AND status = 1 ORDER BY id LIMIT 1), 1);

-- 3. 写入 8 条覆盖全部 6 种状态与 P0~P3 优先级的真实企业工单
INSERT INTO t_ticket (
    id, ticket_no, title, content, category_id, priority, status,
    creator_id, assignee_id, sla_policy_id,
    first_response_due_at, resolve_due_at, responded_at, resolved_at, closed_at,
    escalated, version, is_deleted, created_at, updated_at
) VALUES
-- #1 PENDING (P0 紧急，留给演示抢单/派单)
(1, 'TF202612300001', '【P0】支付网关回调大面积 504 超时',
 '华南区微信支付异步回调接口从 14:20 起出现大量 504 Gateway Timeout，影响订单状态更新，请支付组立即介入排查。',
 2, 'P0', 'PENDING', @uid_user, NULL, 1,
 DATE_ADD(NOW(), INTERVAL 12 MINUTE), DATE_ADD(NOW(), INTERVAL 115 MINUTE), NULL, NULL, NULL,
 0, 0, 0, DATE_SUB(NOW(), INTERVAL 3 MINUTE), DATE_SUB(NOW(), INTERVAL 3 MINUTE)),

-- #2 PENDING (P1 高优，留给演示策略自动分派)
(2, 'TF202612300002', '生产环境 Redis 集群节点内存使用率突破 85%',
 '监控告警显示 redis-node-03 内存持续上涨，疑似存在大 Key 或未设置过期时间的缓存项，需运维组协助分析。',
 1, 'P1', 'PENDING', @uid_user, NULL, 2,
 DATE_ADD(NOW(), INTERVAL 45 MINUTE), DATE_ADD(NOW(), INTERVAL 465 MINUTE), NULL, NULL, NULL,
 0, 0, 0, DATE_SUB(NOW(), INTERVAL 15 MINUTE), DATE_SUB(NOW(), INTERVAL 15 MINUTE)),

-- #3 ESCALATED (P0 超时未响应自动升级，展示红榜与 MQ 升级效果)
(3, 'TF202612300003', '【已升级】华东机房核心数据库连接池耗尽告警',
 '业务高峰期 HikariCP 活跃连接打满（50/50），部分慢查询阻塞超过 30 秒，超时未响应已触发系统自动升级。',
 1, 'P0', 'ESCALATED', @uid_user, NULL, 1,
 DATE_SUB(NOW(), INTERVAL 10 MINUTE), DATE_ADD(NOW(), INTERVAL 95 MINUTE), NULL, NULL, NULL,
 1, 1, 0, DATE_SUB(NOW(), INTERVAL 25 MINUTE), DATE_SUB(NOW(), INTERVAL 10 MINUTE)),

-- #4 IN_PROGRESS (P1 处理中，展示坐席排查与内部备注)
(4, 'TF202612300004', '财务月度对账单导出接口响应超过 20 秒',
 '导出 10 万行对账数据时页面超时，初步怀疑存在大 OFFSET 深分页和未命中联合索引问题。',
 2, 'P1', 'IN_PROGRESS', @uid_user, @uid_agent, 2,
 DATE_ADD(NOW(), INTERVAL 20 MINUTE), DATE_ADD(NOW(), INTERVAL 400 MINUTE), DATE_SUB(NOW(), INTERVAL 28 MINUTE), NULL, NULL,
 0, 1, 0, DATE_SUB(NOW(), INTERVAL 40 MINUTE), DATE_SUB(NOW(), INTERVAL 28 MINUTE)),

-- #5 WAITING_CONFIRM (P2 待提单人确认，展示确认/打回流转)
(5, 'TF202612300005', '企业微信登录回调地址偶发 401 鉴权失败',
 '部分员工早晨首次登录提示 Token 失效，已定位为 JWT 时钟偏移容忍度过小，修复版本已发布，请验证确认。',
 3, 'P2', 'WAITING_CONFIRM', @uid_user, @uid_agent, 3,
 DATE_ADD(NOW(), INTERVAL 120 MINUTE), DATE_ADD(NOW(), INTERVAL 1300 MINUTE), DATE_SUB(NOW(), INTERVAL 90 MINUTE), NULL, NULL,
 0, 2, 0, DATE_SUB(NOW(), INTERVAL 120 MINUTE), DATE_SUB(NOW(), INTERVAL 20 MINUTE)),

-- #6 RESOLVED (P1 已解决，贡献 SLA 达标率)
(6, 'TF202612300006', '新入职研发申请测试环境 MySQL 只读账号',
 '需要开通 test-db-01 库的只读查询权限用于排查联调数据。',
 1, 'P1', 'RESOLVED', @uid_user, @uid_agent, 2,
 DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 18 HOUR), DATE_SUB(NOW(), INTERVAL 25 HOUR), DATE_SUB(NOW(), INTERVAL 22 HOUR), NULL,
 0, 3, 0, DATE_SUB(NOW(), INTERVAL 26 HOUR), DATE_SUB(NOW(), INTERVAL 22 HOUR)),

-- #7 CLOSED (P2 已关闭，展示完整闭环 + 已关闭禁评)
(7, 'TF202612300007', '售后工单列表支持按优先级筛选需求',
 '希望在工作台筛选栏增加 P0~P3 优先级下拉框以便值班主管快速过滤紧急故障。',
 3, 'P2', 'CLOSED', @uid_user, @uid_agent, 3,
 DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 50 HOUR), DATE_SUB(NOW(), INTERVAL 40 HOUR), DATE_SUB(NOW(), INTERVAL 36 HOUR),
 0, 4, 0, DATE_SUB(NOW(), INTERVAL 52 HOUR), DATE_SUB(NOW(), INTERVAL 36 HOUR)),

-- #8 CLOSED (P3 历史超时达标对比数据，让绩效报表 SLA 达标率更真实)
(8, 'TF202612300008', '历史归档日志磁盘空间扩容评估',
 '日志目录使用率达到 72%，申请评估清理策略与冷备归档周期。',
 1, 'P3', 'CLOSED', @uid_user, @uid_agent, 4,
 DATE_SUB(NOW(), INTERVAL 4 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 90 HOUR), DATE_SUB(NOW(), INTERVAL 70 HOUR), DATE_SUB(NOW(), INTERVAL 60 HOUR),
 0, 3, 0, DATE_SUB(NOW(), INTERVAL 110 HOUR), DATE_SUB(NOW(), INTERVAL 60 HOUR));

-- 4. 写入审计流转流水（让详情时间线非常丰富）
INSERT INTO t_ticket_event (ticket_id, operator_id, action, from_status, to_status, remark, created_at) VALUES
(1, @uid_user,  'CREATE',   NULL,              'PENDING',         '用户提交 P0 紧急故障工单', DATE_SUB(NOW(), INTERVAL 3 MINUTE)),
(2, @uid_user,  'CREATE',   NULL,              'PENDING',         '用户提交 Redis 告警工单',  DATE_SUB(NOW(), INTERVAL 15 MINUTE)),
(3, @uid_user,  'CREATE',   NULL,              'PENDING',         '用户提交数据库连接池告警', DATE_SUB(NOW(), INTERVAL 25 MINUTE)),
(3, 0,          'ESCALATE', 'PENDING',         'ESCALATED',       'SLA 超时未响应，系统自动升级', DATE_SUB(NOW(), INTERVAL 10 MINUTE)),
(4, @uid_user,  'CREATE',   NULL,              'PENDING',         '提交慢 SQL 排查工单',      DATE_SUB(NOW(), INTERVAL 40 MINUTE)),
(4, @uid_agent, 'GRAB',     'PENDING',         'IN_PROGRESS',     '坐席抢单受理',            DATE_SUB(NOW(), INTERVAL 28 MINUTE)),
(5, @uid_user,  'CREATE',   NULL,              'PENDING',         '提交登录 401 排查工单',    DATE_SUB(NOW(), INTERVAL 120 MINUTE)),
(5, @uid_admin, 'ASSIGN',   'PENDING',         'IN_PROGRESS',     '策略 [LEAST_LOAD] 自动分派', DATE_SUB(NOW(), INTERVAL 90 MINUTE)),
(5, @uid_agent, 'RESOLVE',  'IN_PROGRESS',     'WAITING_CONFIRM', '已放宽 JWT 时钟偏移并发布', DATE_SUB(NOW(), INTERVAL 20 MINUTE)),
(6, @uid_user,  'CREATE',   NULL,              'PENDING',         '申请测试库只读权限',      DATE_SUB(NOW(), INTERVAL 26 HOUR)),
(6, @uid_agent, 'GRAB',     'PENDING',         'IN_PROGRESS',     '坐席抢单受理',            DATE_SUB(NOW(), INTERVAL 25 HOUR)),
(6, @uid_agent, 'RESOLVE',  'IN_PROGRESS',     'WAITING_CONFIRM', '已开通账号并私发凭证',    DATE_SUB(NOW(), INTERVAL 23 HOUR)),
(6, @uid_user,  'CONFIRM',  'WAITING_CONFIRM', 'RESOLVED',        '已验证可正常连接',        DATE_SUB(NOW(), INTERVAL 22 HOUR)),
(7, @uid_user,  'CREATE',   NULL,              'PENDING',         '提交筛选优化需求',        DATE_SUB(NOW(), INTERVAL 52 HOUR)),
(7, @uid_agent, 'GRAB',     'PENDING',         'IN_PROGRESS',     '坐席接单排期',            DATE_SUB(NOW(), INTERVAL 50 HOUR)),
(7, @uid_agent, 'RESOLVE',  'IN_PROGRESS',     'WAITING_CONFIRM', '已上线优先级筛选与索引',  DATE_SUB(NOW(), INTERVAL 40 HOUR)),
(7, 0,          'CLOSE',    'WAITING_CONFIRM', 'CLOSED',          '逾期未确认，系统自动关单', DATE_SUB(NOW(), INTERVAL 36 HOUR));

-- 5. 写入沟通评论 & 坐席内部备注（直观展示隐私隔离效果）
INSERT INTO t_ticket_comment (ticket_id, user_id, content, is_internal, created_at) VALUES
(4, @uid_agent, '您好，已接单定位，正在通过 EXPLAIN 分析对账单导出 SQL 的执行计划。', 0, DATE_SUB(NOW(), INTERVAL 25 MINUTE)),
(4, @uid_agent, '【内部排查】发现原 SQL 使用 LIMIT 80000,20 导致大量回表，准备改用游标分页 + 联合索引优化。', 1, DATE_SUB(NOW(), INTERVAL 18 MINUTE)),
(5, @uid_agent, '修复补丁已上线，请重新登录确认是否还会出现 401。', 0, DATE_SUB(NOW(), INTERVAL 19 MINUTE));

-- 6. 写入站内通知（展示未读红点与已读效果）
INSERT INTO t_notification (user_id, ticket_id, channel, title, content, is_read, created_at) VALUES
(@uid_admin, 3, 'IN_APP', 'SLA 超时升级告警', '工单 [TF202612300003] 超时无人响应，已自动升级为 ESCALATED', 0, DATE_SUB(NOW(), INTERVAL 10 MINUTE)),
(@uid_user,  5, 'IN_APP', '工单待确认',       '您的工单 [TF202612300005] 已处理完成，请确认结果', 0, DATE_SUB(NOW(), INTERVAL 20 MINUTE)),
(@uid_agent, 4, 'IN_APP', '新工单分派通知',   '您正在处理工单 [TF202612300004]：财务月度对账单导出接口响应超过 20 秒', 1, DATE_SUB(NOW(), INTERVAL 28 MINUTE));

SELECT id, ticket_no, priority, status, title FROM t_ticket ORDER BY id;
