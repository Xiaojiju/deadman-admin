-- SERVICE 出站异步队列（P3a：与推进事务解耦的 Webhook）
CREATE TABLE IF NOT EXISTS flow_outbox (
    id                  BIGINT        NOT NULL COMMENT '主键',
    instance_id         BIGINT        NOT NULL COMMENT '所属实例 ID',
    token_key           VARCHAR(64)            COMMENT '关联 WAIT 令牌键',
    node_code           VARCHAR(64)   NOT NULL COMMENT 'SERVICE 节点编码',
    url                 VARCHAR(1024) NOT NULL COMMENT '回调 URL',
    method              VARCHAR(16)   NOT NULL DEFAULT 'POST' COMMENT 'HTTP 方法',
    request_body        LONGTEXT               COMMENT '请求体 JSON',
    status              VARCHAR(16)   NOT NULL COMMENT 'QUEUED/RUNNING/SUCCEEDED/FAILED',
    attempt_count       INT           NOT NULL DEFAULT 0 COMMENT '已尝试次数',
    next_retry_at       TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '下次重试时间',
    last_error          VARCHAR(2000)          COMMENT '最近错误',
    response_body       VARCHAR(8000)          COMMENT '响应体（截断）',
    timeout_ms          INT                    COMMENT '超时毫秒',
    is_deleted          SMALLINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    create_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_flow_outbox_due (status, next_retry_at, is_deleted),
    KEY idx_flow_outbox_instance (instance_id, node_code, is_deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='服务节点出站消息';
