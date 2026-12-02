-- 流程执行令牌与变量（P2：推进真源与数据流转）
CREATE TABLE IF NOT EXISTS flow_token (
    id                  BIGINT        NOT NULL COMMENT '主键',
    instance_id         BIGINT        NOT NULL COMMENT '所属实例 ID',
    token_key           VARCHAR(64)   NOT NULL COMMENT '令牌业务键',
    node_code           VARCHAR(64)   NOT NULL COMMENT '当前节点编码',
    status              VARCHAR(16)   NOT NULL COMMENT 'ACTIVE/WAIT/CONSUMED/CANCELLED',
    parent_token_key    VARCHAR(64)            COMMENT '父令牌键（分叉子令牌）',
    join_node           VARCHAR(64)            COMMENT '分叉子令牌汇合 JOIN',
    is_deleted          SMALLINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    create_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_flow_token_key (instance_id, token_key, is_deleted),
    KEY idx_flow_token_instance_status (instance_id, status, is_deleted),
    KEY idx_flow_token_parent (instance_id, parent_token_key, status, is_deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='流程执行令牌';

CREATE TABLE IF NOT EXISTS flow_var (
    id                  BIGINT        NOT NULL COMMENT '主键',
    instance_id         BIGINT        NOT NULL COMMENT '所属实例 ID',
    var_key             VARCHAR(64)   NOT NULL COMMENT '变量键',
    var_value           LONGTEXT               COMMENT '变量值',
    scope               VARCHAR(16)   NOT NULL COMMENT 'INSTANCE/NODE',
    node_code           VARCHAR(64)            COMMENT '节点编码；INSTANCE 可空',
    is_deleted          SMALLINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    create_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_flow_var_instance (instance_id, scope, is_deleted),
    KEY idx_flow_var_lookup (instance_id, scope, var_key, is_deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='流程变量';
