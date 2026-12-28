-- TicketFlow Day 5: 批量灌入 10 万条模拟工单数据（MySQL 8.0）
-- 在 Navicat 中打开 ticketflow 库，直接运行本脚本（约 3~6 秒完成）

USE ticketflow;

DROP PROCEDURE IF EXISTS seed_tickets_100k;

DELIMITER $$
CREATE PROCEDURE seed_tickets_100k(IN total_rows INT)
BEGIN
    DECLARE i INT DEFAULT 1;
    DECLARE batch_size INT DEFAULT 2000;
    DECLARE v_status VARCHAR(32);
    DECLARE v_priority VARCHAR(16);
    DECLARE v_sla_id BIGINT;
    DECLARE v_creator BIGINT;
    DECLARE v_assignee BIGINT;
    DECLARE v_created DATETIME;
    DECLARE v_responded DATETIME;
    DECLARE v_resolved DATETIME;
    DECLARE v_closed DATETIME;

    SET autocommit = 0;

    WHILE i <= total_rows DO
        -- 按真实业务比例分布优先级：P0(5%) P1(15%) P2(50%) P3(30%)
        SET v_priority = CASE
            WHEN i % 20 = 0 THEN 'P0'
            WHEN i % 20 IN (1, 2, 3) THEN 'P1'
            WHEN i % 20 BETWEEN 4 AND 13 THEN 'P2'
            ELSE 'P3'
        END;

        SET v_sla_id = CASE v_priority
            WHEN 'P0' THEN 1
            WHEN 'P1' THEN 2
            WHEN 'P2' THEN 3
            ELSE 4
        END;

        -- 分布状态：PENDING(10%) IN_PROGRESS(15%) WAITING_CONFIRM(10%) ESCALATED(5%) RESOLVED(20%) CLOSED(40%)
        SET v_status = CASE
            WHEN i % 20 IN (0, 1) THEN 'PENDING'
            WHEN i % 20 IN (2, 3, 4) THEN 'IN_PROGRESS'
            WHEN i % 20 IN (5, 6) THEN 'WAITING_CONFIRM'
            WHEN i % 20 = 7 THEN 'ESCALATED'
            WHEN i % 20 IN (8, 9, 10, 11) THEN 'RESOLVED'
            ELSE 'CLOSED'
        END;

        SET v_creator = 1 + (i % 10);
        SET v_assignee = IF(v_status = 'PENDING', NULL, 2 + (i % 5));
        SET v_created = DATE_SUB(NOW(), INTERVAL (i % 86400) MINUTE);
        SET v_responded = IF(v_status = 'PENDING', NULL, DATE_ADD(v_created, INTERVAL (5 + (i % 90)) MINUTE));
        SET v_resolved = IF(v_status IN ('RESOLVED', 'CLOSED'), DATE_ADD(v_created, INTERVAL (60 + (i % 300)) MINUTE), NULL);
        SET v_closed = IF(v_status = 'CLOSED', DATE_ADD(v_resolved, INTERVAL 60 MINUTE), NULL);

        INSERT INTO t_ticket (
            ticket_no, title, content, category_id, priority, status,
            creator_id, assignee_id, sla_policy_id,
            first_response_due_at, resolve_due_at,
            responded_at, resolved_at, closed_at,
            escalated, version, is_deleted, created_at, updated_at
        ) VALUES (
            CONCAT('TFSEED', LPAD(i, 8, '0')),
            CONCAT('压测模拟工单 #', i, ' - ', v_priority, ' 故障排查'),
            CONCAT('这是用于 Day 5 MySQL 索引与深分页调优实验的第 ', i, ' 条模拟工单正文内容。'),
            1 + (i % 3),
            v_priority,
            v_status,
            v_creator,
            v_assignee,
            v_sla_id,
            DATE_ADD(v_created, INTERVAL 60 MINUTE),
            DATE_ADD(v_created, INTERVAL 480 MINUTE),
            v_responded,
            v_resolved,
            v_closed,
            IF(v_status = 'ESCALATED', 1, 0),
            0,
            0,
            v_created,
            v_created
        );

        IF i % batch_size = 0 THEN
            COMMIT;
        END IF;

        SET i = i + 1;
    END WHILE;

    COMMIT;
    SET autocommit = 1;
END$$
DELIMITER ;

-- 执行灌入 10 万条数据
CALL seed_tickets_100k(100000);

-- 查看总行数与表统计信息更新（确保优化器统计准确）
ANALYZE TABLE t_ticket;
SELECT COUNT(*) AS total_tickets FROM t_ticket;

-- 【清理方法】实验结束后如果想清空模拟数据，取消下面注释执行即可：
-- DELETE FROM t_ticket WHERE ticket_no LIKE 'TFSEED%';
