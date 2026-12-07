-- deadman-extension-workflow 集成测试用 H2（MySQL 兼容模式）

CREATE TABLE IF NOT EXISTS flow_definition (
    id                  BIGINT        NOT NULL,
    def_key             VARCHAR(64)   NOT NULL,
    version             INT           NOT NULL DEFAULT 0,
    status              VARCHAR(32)   NOT NULL,
    title               VARCHAR(128)  NOT NULL,
    category            VARCHAR(64),
    urgency             VARCHAR(32),
    dsl_json            CLOB,
    form_schema_json    CLOB,
    published_at        TIMESTAMP,
    is_deleted          SMALLINT      NOT NULL DEFAULT 0,
    create_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS flow_def_node (
    id                  BIGINT        NOT NULL,
    definition_id       BIGINT        NOT NULL,
    node_code           VARCHAR(64)   NOT NULL,
    node_type           VARCHAR(32)   NOT NULL,
    node_name           VARCHAR(128)  NOT NULL,
    sort_order          INT           NOT NULL DEFAULT 0,
    assignee_type       VARCHAR(32),
    assignee_ref        VARCHAR(128),
    sla_hours           INT,
    approve_mode        VARCHAR(16)   NOT NULL DEFAULT 'SINGLE',
    config_json         CLOB,
    is_deleted          SMALLINT      NOT NULL DEFAULT 0,
    create_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS flow_def_edge (
    id                  BIGINT        NOT NULL,
    definition_id       BIGINT        NOT NULL,
    from_node           VARCHAR(64)   NOT NULL,
    to_node             VARCHAR(64)   NOT NULL,
    sort_order          INT           NOT NULL DEFAULT 0,
    condition_expr      VARCHAR(512),
    is_default          SMALLINT      NOT NULL DEFAULT 0,
    is_deleted          SMALLINT      NOT NULL DEFAULT 0,
    create_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS flow_instance (
    id                  BIGINT        NOT NULL,
    definition_id       BIGINT        NOT NULL,
    def_key             VARCHAR(64)   NOT NULL,
    def_version         INT           NOT NULL,
    biz_no              VARCHAR(64)   NOT NULL,
    status              VARCHAR(32)   NOT NULL,
    starter_user_id     BIGINT        NOT NULL,
    current_node_code   VARCHAR(64),
    form_json           CLOB,
    started_at          TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ended_at            TIMESTAMP,
    is_deleted          SMALLINT      NOT NULL DEFAULT 0,
    create_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS flow_token (
    id                  BIGINT        NOT NULL,
    instance_id         BIGINT        NOT NULL,
    token_key           VARCHAR(64)   NOT NULL,
    node_code           VARCHAR(64)   NOT NULL,
    status              VARCHAR(16)   NOT NULL,
    parent_token_key    VARCHAR(64),
    join_node           VARCHAR(64),
    is_deleted          SMALLINT      NOT NULL DEFAULT 0,
    create_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS flow_var (
    id                  BIGINT        NOT NULL,
    instance_id         BIGINT        NOT NULL,
    var_key             VARCHAR(64)   NOT NULL,
    var_value           CLOB,
    scope               VARCHAR(16)   NOT NULL,
    node_code           VARCHAR(64)   NOT NULL DEFAULT '',
    is_deleted          SMALLINT      NOT NULL DEFAULT 0,
    create_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE (instance_id, scope, var_key, node_code, is_deleted)
);

CREATE TABLE IF NOT EXISTS flow_outbox (
    id                  BIGINT        NOT NULL,
    instance_id         BIGINT        NOT NULL,
    token_key           VARCHAR(64)   NOT NULL DEFAULT '',
    node_code           VARCHAR(64)   NOT NULL,
    url                 VARCHAR(1024) NOT NULL,
    method              VARCHAR(16)   NOT NULL DEFAULT 'POST',
    request_body        CLOB,
    status              VARCHAR(16)   NOT NULL,
    attempt_count       INT           NOT NULL DEFAULT 0,
    next_retry_at       TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_error          VARCHAR(2000),
    response_body       VARCHAR(8000),
    timeout_ms          INT,
    is_deleted          SMALLINT      NOT NULL DEFAULT 0,
    create_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE (instance_id, node_code, token_key, is_deleted)
);

CREATE TABLE IF NOT EXISTS flow_task (
    id                  BIGINT        NOT NULL,
    instance_id         BIGINT        NOT NULL,
    node_code           VARCHAR(64)   NOT NULL,
    node_name           VARCHAR(128)  NOT NULL,
    assignee_user_id    BIGINT        NOT NULL,
    task_kind           VARCHAR(16)   NOT NULL DEFAULT 'APPROVE',
    source_task_id      BIGINT,
    status              VARCHAR(32)   NOT NULL,
    comment_text        VARCHAR(2000),
    due_time            TIMESTAMP,
    completed_at        TIMESTAMP,
    is_deleted          SMALLINT      NOT NULL DEFAULT 0,
    create_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS flow_def_publish_log (
    id                  BIGINT        NOT NULL,
    def_key             VARCHAR(64)   NOT NULL,
    definition_id       BIGINT        NOT NULL,
    from_version        INT           NOT NULL DEFAULT 0,
    to_version          INT           NOT NULL,
    actor_user_id       BIGINT,
    changes_json        CLOB          NOT NULL,
    is_deleted          SMALLINT      NOT NULL DEFAULT 0,
    create_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS flow_archive (
    id                  BIGINT        NOT NULL,
    instance_id         BIGINT        NOT NULL,
    biz_no              VARCHAR(64)   NOT NULL,
    definition_id       BIGINT        NOT NULL,
    def_key             VARCHAR(64)   NOT NULL,
    def_version         INT           NOT NULL,
    status              VARCHAR(32)   NOT NULL,
    starter_user_id     BIGINT        NOT NULL,
    schema_version      INT           NOT NULL DEFAULT 1,
    snapshot_json       CLOB          NOT NULL,
    archived_at         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted          SMALLINT      NOT NULL DEFAULT 0,
    create_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);
