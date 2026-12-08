-- deadman-extension-file 集成测试用 H2（MySQL 兼容模式）

CREATE TABLE IF NOT EXISTS plugin_file_metadata (
    id                  BIGINT        NOT NULL,
    file_code           VARCHAR(64)   NOT NULL,
    original_filename   VARCHAR(512)  NOT NULL,
    content_type        VARCHAR(128),
    size_bytes          BIGINT        NOT NULL,
    provider_id         VARCHAR(32)   NOT NULL,
    storage_key         VARCHAR(1024) NOT NULL,
    storage_bucket      VARCHAR(128),
    access_url          VARCHAR(1024),
    biz_type            VARCHAR(64),
    uploader_user_id    BIGINT,
    access_level        VARCHAR(8)    NOT NULL DEFAULT 'L2',
    watermark_enabled   SMALLINT      NOT NULL DEFAULT 0,
    lock_copy           SMALLINT      NOT NULL DEFAULT 0,
    siem_audit          SMALLINT      NOT NULL DEFAULT 1,
    allowed_department_ids VARCHAR(2000),
    allowed_role_ids    VARCHAR(2000),
    is_deleted          SMALLINT      NOT NULL DEFAULT 0,
    create_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_plugin_file_metadata_code UNIQUE (file_code)
);

CREATE TABLE IF NOT EXISTS plugin_file_directory (
    id                  BIGINT        NOT NULL,
    dir_code            VARCHAR(64)   NOT NULL,
    dir_name            VARCHAR(64)   NOT NULL,
    parent_id           BIGINT,
    remark              VARCHAR(512),
    system_builtin      SMALLINT      NOT NULL DEFAULT 0,
    policy_mode         VARCHAR(16)   NOT NULL DEFAULT 'INHERIT',
    access_level        VARCHAR(8),
    allowed_department_ids VARCHAR(2000),
    allowed_role_ids    VARCHAR(2000),
    inherit_watermark   SMALLINT      NOT NULL DEFAULT 1,
    sort_order          INT           NOT NULL DEFAULT 0,
    is_deleted          SMALLINT      NOT NULL DEFAULT 0,
    create_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_plugin_file_directory_code UNIQUE (dir_code)
);
