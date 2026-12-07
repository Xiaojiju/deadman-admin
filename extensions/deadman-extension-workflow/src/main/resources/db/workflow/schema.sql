-- deadman-extension-workflow 流程引擎表（MySQL 8+）
-- 字段演进：只追加、不改语义、不删除；枚举只增不删。

CREATE TABLE IF NOT EXISTS flow_definition (
    id                  BIGINT        NOT NULL COMMENT '主键',
    def_key             VARCHAR(64)   NOT NULL COMMENT '流程定义键（同键多版本）',
    version             INT           NOT NULL DEFAULT 0 COMMENT '版本号，草稿为 0，发布后从 1 递增',
    status              VARCHAR(32)   NOT NULL COMMENT 'DRAFT/PUBLISHED/DEPRECATED',
    title               VARCHAR(128)  NOT NULL COMMENT '流程标题',
    category            VARCHAR(64)            COMMENT '分类',
    urgency             VARCHAR(32)            COMMENT '紧急度',
    dsl_json            LONGTEXT               COMMENT '画布 DSL 快照（不参与引擎流转）',
    form_schema_json    LONGTEXT               COMMENT '表单编排 Schema JSON（字段 label/key/控件/系统控件）',
    published_at        TIMESTAMP     NULL DEFAULT NULL COMMENT '发布时间',
    is_deleted          SMALLINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    create_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_flow_definition_key_ver (def_key, version, is_deleted),
    KEY idx_flow_definition_status (status, is_deleted),
    KEY idx_flow_definition_key (def_key, is_deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='流程定义主表';

CREATE TABLE IF NOT EXISTS flow_def_node (
    id                  BIGINT        NOT NULL COMMENT '主键',
    definition_id       BIGINT        NOT NULL COMMENT '所属流程定义 ID',
    node_code           VARCHAR(64)   NOT NULL COMMENT '节点编码（定义内唯一）',
    node_type           VARCHAR(32)   NOT NULL COMMENT 'START/APPROVE/GATEWAY/INCLUSIVE/PARALLEL/JOIN/SERVICE/END',
    node_name           VARCHAR(128)  NOT NULL COMMENT '节点名称',
    sort_order          INT           NOT NULL DEFAULT 0 COMMENT '排序号',
    assignee_type       VARCHAR(32)            COMMENT '审批人类型：USER/ROLE/MANAGER',
    assignee_ref        VARCHAR(128)           COMMENT '审批人引用（用户 ID / 角色编码等）',
    sla_hours           INT                    COMMENT 'SLA 小时数',
    approve_mode        VARCHAR(16)   NOT NULL DEFAULT 'SINGLE' COMMENT '办理策略：SINGLE/ALL/ANY',
    config_json         LONGTEXT               COMMENT '节点配置 JSON；SERVICE: {url,method,timeoutMs}',
    is_deleted          SMALLINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    create_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_flow_def_node_code (definition_id, node_code, is_deleted),
    KEY idx_flow_def_node_def (definition_id, is_deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='流程定义节点';

CREATE TABLE IF NOT EXISTS flow_def_edge (
    id                  BIGINT        NOT NULL COMMENT '主键',
    definition_id       BIGINT        NOT NULL COMMENT '所属流程定义 ID',
    from_node           VARCHAR(64)   NOT NULL COMMENT '起始节点编码',
    to_node             VARCHAR(64)   NOT NULL COMMENT '目标节点编码',
    sort_order          INT           NOT NULL DEFAULT 0 COMMENT '同起点多边时的排序',
    condition_expr      VARCHAR(512)           COMMENT '互斥网关出边条件（SpEL，变量 form）',
    is_default          SMALLINT      NOT NULL DEFAULT 0 COMMENT '是否默认边：1-是，0-否',
    is_deleted          SMALLINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    create_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_flow_def_edge_def (definition_id, is_deleted),
    KEY idx_flow_def_edge_from (definition_id, from_node, is_deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='流程定义连线';

CREATE TABLE IF NOT EXISTS flow_instance (
    id                  BIGINT        NOT NULL COMMENT '主键',
    definition_id       BIGINT        NOT NULL COMMENT '发起时绑定的定义 ID',
    def_key             VARCHAR(64)   NOT NULL COMMENT '流程定义键',
    def_version         INT           NOT NULL COMMENT '发起时绑定的定义版本',
    biz_no              VARCHAR(64)   NOT NULL COMMENT '业务流水号',
    status              VARCHAR(32)   NOT NULL COMMENT 'RUNNING/COMPLETED/REJECTED/CANCELLED',
    starter_user_id     BIGINT        NOT NULL COMMENT '发起人用户 ID',
    current_node_code   VARCHAR(64)            COMMENT '当前节点编码',
    form_json           LONGTEXT               COMMENT '业务表单 JSON（不含流转规则）',
    started_at          TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发起时间',
    ended_at            TIMESTAMP     NULL DEFAULT NULL COMMENT '结束时间',
    is_deleted          SMALLINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    create_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_flow_instance_biz_no (biz_no, is_deleted),
    KEY idx_flow_instance_starter (starter_user_id, status, is_deleted),
    KEY idx_flow_instance_def (def_key, def_version, is_deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='流程实例';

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
    UNIQUE KEY uk_flow_var_key (instance_id, scope, var_key, node_code, is_deleted),
    KEY idx_flow_var_instance (instance_id, scope, is_deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='流程变量';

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
    UNIQUE KEY uk_flow_outbox_idem (instance_id, node_code, token_key, is_deleted),
    KEY idx_flow_outbox_due (status, next_retry_at, is_deleted),
    KEY idx_flow_outbox_instance (instance_id, node_code, is_deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='服务节点出站消息';

CREATE TABLE IF NOT EXISTS flow_task (
    id                  BIGINT        NOT NULL COMMENT '主键',
    instance_id         BIGINT        NOT NULL COMMENT '所属实例 ID',
    node_code           VARCHAR(64)   NOT NULL COMMENT '节点编码',
    node_name           VARCHAR(128)  NOT NULL COMMENT '节点名称快照',
    assignee_user_id    BIGINT        NOT NULL COMMENT '办理人用户 ID',
    task_kind           VARCHAR(16)   NOT NULL DEFAULT 'APPROVE' COMMENT '任务种类：APPROVE/CC',
    source_task_id      BIGINT                 COMMENT '加签来源任务 ID；空为节点原始待办',
    status              VARCHAR(32)   NOT NULL COMMENT 'PENDING/APPROVED/REJECTED/CANCELLED/TRANSFERRED/CC_UNREAD/CC_READ',
    comment_text        VARCHAR(2000)          COMMENT '审批批注',
    due_time            TIMESTAMP     NULL DEFAULT NULL COMMENT 'SLA 截止时间',
    completed_at        TIMESTAMP     NULL DEFAULT NULL COMMENT '完成时间',
    is_deleted          SMALLINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    create_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_flow_task_assignee (assignee_user_id, status, is_deleted),
    KEY idx_flow_task_assignee_kind (assignee_user_id, task_kind, status, is_deleted),
    KEY idx_flow_task_instance (instance_id, is_deleted),
    KEY idx_flow_task_due (due_time, status, is_deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='流程任务';

CREATE TABLE IF NOT EXISTS flow_def_publish_log (
    id                  BIGINT        NOT NULL COMMENT '主键',
    def_key             VARCHAR(64)   NOT NULL COMMENT '流程定义键',
    definition_id       BIGINT        NOT NULL COMMENT '本次发布后的定义 ID',
    from_version        INT           NOT NULL DEFAULT 0 COMMENT '上一版本号；首次为 0',
    to_version          INT           NOT NULL COMMENT '本次发布版本号',
    actor_user_id       BIGINT                 COMMENT '操作人用户 ID',
    changes_json        LONGTEXT      NOT NULL COMMENT '语义变更 JSON 数组',
    is_deleted          SMALLINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    create_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_flow_def_publish_log_key (def_key, to_version, is_deleted),
    KEY idx_flow_def_publish_log_def (definition_id, is_deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='流程定义发布语义变更审计';

CREATE TABLE IF NOT EXISTS flow_archive (
    id                  BIGINT        NOT NULL COMMENT '主键',
    instance_id         BIGINT        NOT NULL COMMENT '原流程实例 ID',
    biz_no              VARCHAR(64)   NOT NULL COMMENT '业务流水号',
    definition_id       BIGINT        NOT NULL COMMENT '发起时绑定的定义 ID',
    def_key             VARCHAR(64)   NOT NULL COMMENT '流程定义键',
    def_version         INT           NOT NULL COMMENT '发起时绑定的定义版本',
    status              VARCHAR(32)   NOT NULL COMMENT '终态：COMPLETED/REJECTED',
    starter_user_id     BIGINT        NOT NULL COMMENT '发起人用户 ID',
    schema_version      INT           NOT NULL DEFAULT 1 COMMENT '归档快照 Schema 版本',
    snapshot_json       LONGTEXT      NOT NULL COMMENT '冻结归档快照 JSON',
    archived_at         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '归档时间',
    is_deleted          SMALLINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    create_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_flow_archive_instance (instance_id, is_deleted),
    KEY idx_flow_archive_biz_no (biz_no, is_deleted),
    KEY idx_flow_archive_starter (starter_user_id, status, is_deleted),
    KEY idx_flow_archive_archived_at (archived_at, is_deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='流程归档快照（只读）';
