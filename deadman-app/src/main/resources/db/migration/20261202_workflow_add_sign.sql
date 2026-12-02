-- 加签来源任务：运行时后加签插入的审批待办指向源任务
ALTER TABLE flow_task
    ADD COLUMN source_task_id BIGINT NULL COMMENT '加签来源任务 ID；空为节点原始待办' AFTER task_kind;
