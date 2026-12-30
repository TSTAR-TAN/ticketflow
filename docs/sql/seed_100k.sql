-- TicketFlow Day 5: 批量灌入 10 万条模拟工单数据（MySQL 8.0）
-- 在 Navicat 中直接运行即可，耗时约 3~8 秒
-- 如需清理模拟数据，执行文末的 DELETE 语句即可

USE ticketflow;

DROP PROCEDURE IF EXISTS seed_tickets_100k;

DELIMITER $$
CREATE PROCEDURE seed_tickets_100k()
BEGIN
    DECLARE i INT DEFAULT 1;
    DECLARE batch_size INT DEFAULT 5000;
    DECLARE total_rows INT DEFAULT 100000;
    DECLARE old_autocommit INT DEFAULT @@autocommit;

    SET autocommit = 0;

    WHILE i <= total_rows DO
        INSERT INTO t_ticket (
            ticket_no, title, content, category_id, priority, status,
            creator_id, assignee_id, sla_policy_id,
            first_response_due_at, resolve_due_at,
            responded_at, resolved_at, closed_at,
            escalated, version, is_deleted, created_at, updated_at
        )
        SELECT
            CONCAT('TFSEED', LPAD(n, 7, '0')),
            CONCAT('模拟压测工单 #', n, ' - 接口响应超时排查'),
            CONCAT('模拟工单详细日志内容，用于测试 MySQL 联合索引、回表与深分页优化，编号=', n),
            (n % 3) + 1,
            ELT((n % 4) + 1, 'P0', 'P1', 'P2', 'P3'),
            ELT((n % 6) + 1, 'PENDING', 'IN_PROGRESS', 'WAITING_CONFIRM', 'ESCALATED', 'RESOLVED', 'CLOSED'),
            1,
            CASE WHEN (n % 6) = 0 THEN NULL ELSE ((n % 3) + 2) END,
            (n % 4) + 1,
            DATE_ADD(DATE_SUB(NOW(), INTERVAL (n % 90) DAY), INTERVAL 60 MINUTE),
            DATE_ADD(DATE_SUB(NOW(), INTERVAL (n % 90) DAY), INTERVAL 480 MINUTE),
            CASE WHEN (n % 6) = 0 THEN NULL ELSE DATE_ADD(DATE_SUB(NOW(), INTERVAL (n % 90) DAY), INTERVAL (n % 50) MINUTE) END,
            CASE WHEN (n % 6) IN (4, 5) THEN DATE_ADD(DATE_SUB(NOW(), INTERVAL (n % 90) DAY), INTERVAL 180 MINUTE) ELSE NULL END,
            CASE WHEN (n % 6) = 5 THEN DATE_ADD(DATE_SUB(NOW(), INTERVAL (n % 90) DAY), INTERVAL 240 MINUTE) ELSE NULL END,
            CASE WHEN (n % 6) = 3 THEN 1 ELSE 0 END,
            0,
            0,
            DATE_SUB(NOW(), INTERVAL (n % 90) DAY),
            DATE_SUB(NOW(), INTERVAL (n % 90) DAY)
        FROM (
            WITH RECURSIVE seq AS (
                SELECT i AS n
                UNION ALL
                SELECT n + 1 FROM seq WHERE n < LEAST(i + batch_size - 1, total_rows)
            )
            SELECT n FROM seq
        ) t;

        COMMIT;
        SET i = i + batch_size;
    END WHILE;

    SET autocommit = old_autocommit;
END$$
DELIMITER ;

-- 调大单次递归上限以支持 5000 行分批插入
SET SESSION cte_max_recursion_depth = 10000;
CALL seed_tickets_100k();
DROP PROCEDURE IF EXISTS seed_tickets_100k;

-- 验证当前总行数
SELECT COUNT(*) AS total_tickets FROM t_ticket;

-- ============================================================
-- 实验结束后如需清理模拟数据，取消下面注释单独执行即可：
-- DELETE FROM t_ticket WHERE ticket_no LIKE 'TFSEED%';
-- ============================================================
