-- TicketFlow Day 5: EXPLAIN 索引与深分页调优实验脚本
-- 请在执行完 seed_100k.sql（10 万行数据）后，在 Navicat 中逐条选中运行并记录耗时与 EXPLAIN 结果

USE ticketflow;

-- =====================================================================
-- 实验 1：复合条件筛选（全表扫描 ALL vs 联合索引 idx_status_priority_created）
-- =====================================================================

-- 1A. 强制忽略联合索引（模拟没有建索引的慢查询）
EXPLAIN
SELECT id, ticket_no, title, status, priority, created_at
FROM t_ticket IGNORE INDEX (idx_status_priority_created)
WHERE status = 'PENDING'
  AND priority = 'P0'
  AND created_at >= DATE_SUB(NOW(), INTERVAL 30 DAY)
ORDER BY created_at DESC
LIMIT 20;

-- 1B. 正常命中联合索引 (status, priority, created_at)
-- 观察：type 由 ALL 变为 range，key 命中 idx_status_priority_created，rows 大幅下降且无 Using filesort
EXPLAIN
SELECT id, ticket_no, title, status, priority, created_at
FROM t_ticket
WHERE status = 'PENDING'
  AND priority = 'P0'
  AND created_at >= DATE_SUB(NOW(), INTERVAL 30 DAY)
ORDER BY created_at DESC
LIMIT 20;


-- =====================================================================
-- 实验 2：深分页优化（普通 OFFSET vs 延迟关联 vs 游标分页）
-- =====================================================================

-- 2A. 传统深分页（需要扫描并丢弃前 80000 行）
EXPLAIN
SELECT id, ticket_no, title, status, priority, created_at
FROM t_ticket
WHERE is_deleted = 0
ORDER BY id DESC
LIMIT 80000, 20;

-- 2B. 延迟关联（先走覆盖索引只查 20 个主键 id，再回表 JOIN）
EXPLAIN
SELECT t.id, t.ticket_no, t.title, t.status, t.priority, t.created_at
FROM t_ticket t
INNER JOIN (
    SELECT id FROM t_ticket WHERE is_deleted = 0 ORDER BY id DESC LIMIT 80000, 20
) tmp ON t.id = tmp.id
ORDER BY t.id DESC;

-- 2C. 游标分页（记住上一页最后一条的 id，比如 20000，直接 B+ 树定位）
-- 观察：rows 骤降到 20 左右，无论翻到第几千页耗时都稳定在个位数毫秒
EXPLAIN
SELECT id, ticket_no, title, status, priority, created_at
FROM t_ticket
WHERE is_deleted = 0
  AND id < 20000
ORDER BY id DESC
LIMIT 20;


-- =====================================================================
-- 实验 3：索引失效经典陷阱（对索引列使用函数 vs 范围查询）
-- =====================================================================

-- 3A. 错误写法：在索引列 created_at 上套 DATE() 函数，导致范围索引无法使用
EXPLAIN
SELECT id, ticket_no, created_at
FROM t_ticket
WHERE status = 'PENDING'
  AND priority = 'P0'
  AND DATE(created_at) = CURDATE();

-- 3B. 正确写法：改写为半开区间范围查询，完整命中联合索引
EXPLAIN
SELECT id, ticket_no, created_at
FROM t_ticket
WHERE status = 'PENDING'
  AND priority = 'P0'
  AND created_at >= CURDATE()
  AND created_at < DATE_ADD(CURDATE(), INTERVAL 1 DAY);
