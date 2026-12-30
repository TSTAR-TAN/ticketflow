-- TicketFlow Day 5: MySQL EXPLAIN 索引与深分页调优实验脚本
-- 请先运行 seed_100k.sql 灌入 10 万条数据，再在 Navicat 中逐条执行下面 3 组对比！
-- 记录每条 SQL 在 Navicat 底部的真实耗时(ms)及 EXPLAIN 的 type / key / rows / Extra

USE ticketflow;

-- ============================================================
-- 实验 1：复合筛选 — 无索引全表扫描 vs 联合索引 (status, priority, created_at)
-- ============================================================

-- 1A. 强制忽略联合索引（模拟未建索引时的全表扫描）
EXPLAIN
SELECT id, ticket_no, title, status, priority, created_at
FROM t_ticket IGNORE INDEX (idx_status_priority_created)
WHERE status = 'PENDING'
  AND priority = 'P0'
  AND created_at >= DATE_SUB(NOW(), INTERVAL 30 DAY)
ORDER BY created_at DESC
LIMIT 20;

-- 真实执行计时（记下耗时）
SELECT id, ticket_no, title, status, priority, created_at
FROM t_ticket IGNORE INDEX (idx_status_priority_created)
WHERE status = 'PENDING'
  AND priority = 'P0'
  AND created_at >= DATE_SUB(NOW(), INTERVAL 30 DAY)
ORDER BY created_at DESC
LIMIT 20;

-- 1B. 正常走联合索引 idx_status_priority_created（对比 type=range, key, rows 与耗时）
EXPLAIN
SELECT id, ticket_no, title, status, priority, created_at
FROM t_ticket
WHERE status = 'PENDING'
  AND priority = 'P0'
  AND created_at >= DATE_SUB(NOW(), INTERVAL 30 DAY)
ORDER BY created_at DESC
LIMIT 20;

-- 真实执行计时（记下耗时）
SELECT id, ticket_no, title, status, priority, created_at
FROM t_ticket
WHERE status = 'PENDING'
  AND priority = 'P0'
  AND created_at >= DATE_SUB(NOW(), INTERVAL 30 DAY)
ORDER BY created_at DESC
LIMIT 20;


-- ============================================================
-- 实验 2：深分页 — LIMIT 80000, 20 vs 延迟关联 vs 游标分页 (WHERE id < lastId)
-- ============================================================

-- 2A. 传统大 OFFSET 深分页（扫描并丢弃前 80000 行）
EXPLAIN
SELECT id, ticket_no, title, status, priority, created_at
FROM t_ticket
WHERE is_deleted = 0
ORDER BY id DESC
LIMIT 80000, 20;

SELECT id, ticket_no, title, status, priority, created_at
FROM t_ticket
WHERE is_deleted = 0
ORDER BY id DESC
LIMIT 80000, 20;

-- 2B. 延迟关联（先覆盖索引定位 20 个主键，再回表 JOIN）
EXPLAIN
SELECT t.id, t.ticket_no, t.title, t.status, t.priority, t.created_at
FROM t_ticket t
INNER JOIN (
    SELECT id FROM t_ticket WHERE is_deleted = 0 ORDER BY id DESC LIMIT 80000, 20
) sub ON t.id = sub.id
ORDER BY t.id DESC;

SELECT t.id, t.ticket_no, t.title, t.status, t.priority, t.created_at
FROM t_ticket t
INNER JOIN (
    SELECT id FROM t_ticket WHERE is_deleted = 0 ORDER BY id DESC LIMIT 80000, 20
) sub ON t.id = sub.id
ORDER BY t.id DESC;

-- 2C. 游标深分页（本项目 GET /api/tickets/cursor 采用的方案，只扫 20 行）
-- 假设上一页最后一条 id 为 20000
EXPLAIN
SELECT id, ticket_no, title, status, priority, created_at
FROM t_ticket
WHERE is_deleted = 0 AND id < 20000
ORDER BY id DESC
LIMIT 20;

SELECT id, ticket_no, title, status, priority, created_at
FROM t_ticket
WHERE is_deleted = 0 AND id < 20000
ORDER BY id DESC
LIMIT 20;


-- ============================================================
-- 实验 3：索引失效陷阱 — 索引列上用函数 vs 范围查询
-- ============================================================

-- 3A. 错误写法：在索引列 created_at 上套函数 DATE() 导致无法利用时间索引区间
EXPLAIN
SELECT id, ticket_no, created_at
FROM t_ticket
WHERE status = 'PENDING' AND priority = 'P0' AND DATE(created_at) = CURDATE();

-- 3B. 正确写法：改成左闭右开范围查询，完整命中联合索引
EXPLAIN
SELECT id, ticket_no, created_at
FROM t_ticket
WHERE status = 'PENDING' AND priority = 'P0'
  AND created_at >= CURDATE()
  AND created_at < DATE_ADD(CURDATE(), INTERVAL 1 DAY);
