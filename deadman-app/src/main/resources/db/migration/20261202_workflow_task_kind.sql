-- 流程任务种类：APPROVE 办理 / CC 抄送（存量行默认为 APPROVE）
ALTER TABLE flow_task
    ADD COLUMN task_kind VARCHAR(16) NOT NULL DEFAULT 'APPROVE' COMMENT '任务种类：APPROVE/CC' AFTER assignee_user_id;

CREATE INDEX idx_flow_task_assignee_kind ON flow_task (assignee_user_id, task_kind, status, is_deleted);
