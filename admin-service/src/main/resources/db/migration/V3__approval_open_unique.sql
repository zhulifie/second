-- 第二版补充：同一业务单据（biz_type + biz_id）同一时刻只能有一条未结束流程
-- 未结束 = APPROVING（审批中）或 RETURNED（已退回）
--
-- MySQL / MariaDB 没有部分唯一索引，这里用两个 STORED 生成列：
--   状态为 APPROVING / RETURNED 时，生成列等于 biz_type / biz_id；
--   终态（APPROVED / REJECTED / WITHDRAWN）时，生成列为 NULL。
-- 唯一索引允许多个 NULL，所以同一单据可以有多条终态历史，但未结束流程最多一条。
-- 用两列而不是拼成一个字符串，避免 biz_type / biz_id 中含分隔符时产生歧义。
--
-- 若库中已存在同一单据的多条未结束流程，本迁移会因唯一索引冲突而失败；
-- 此时请先人工确认保留哪一条，不要直接删除数据。排查 SQL：
--   SELECT biz_type, biz_id, COUNT(*) c, GROUP_CONCAT(id) ids
--   FROM approval_flow WHERE status IN ('APPROVING', 'RETURNED')
--   GROUP BY biz_type, biz_id HAVING c > 1;

ALTER TABLE approval_flow
    ADD COLUMN open_biz_type VARCHAR(64)
        GENERATED ALWAYS AS (CASE WHEN status IN ('APPROVING', 'RETURNED') THEN biz_type ELSE NULL END) STORED
        COMMENT '未结束流程的 biz_type，终态为 NULL',
    ADD COLUMN open_biz_id VARCHAR(64)
        GENERATED ALWAYS AS (CASE WHEN status IN ('APPROVING', 'RETURNED') THEN biz_id ELSE NULL END) STORED
        COMMENT '未结束流程的 biz_id，终态为 NULL',
    ADD UNIQUE KEY uk_approval_flow_open_biz (open_biz_type, open_biz_id);
