-- deadman-extension-file 文件元数据表（MySQL 8+）

CREATE TABLE IF NOT EXISTS plugin_file_metadata (
    id                  BIGINT        NOT NULL COMMENT '主键',
    file_code           VARCHAR(64)   NOT NULL COMMENT '对外文件编码',
    original_filename   VARCHAR(512)  NOT NULL COMMENT '原始文件名',
    content_type        VARCHAR(128)           COMMENT 'MIME 类型',
    size_bytes          BIGINT        NOT NULL COMMENT '文件大小（字节）',
    provider_id         VARCHAR(32)   NOT NULL COMMENT '存储 Provider 标识',
    storage_key         VARCHAR(1024) NOT NULL COMMENT '存储键（相对路径或对象 Key）',
    storage_bucket      VARCHAR(128)           COMMENT '物理存储桶名（OSS 等多 Bucket 场景）',
    access_url          VARCHAR(1024)          COMMENT '可直接访问的 URL',
    biz_type            VARCHAR(64)            COMMENT '业务分类',
    uploader_user_id    BIGINT                 COMMENT '上传人用户 ID',
    access_level        VARCHAR(8)    NOT NULL DEFAULT 'L2' COMMENT '访问密级 L1-L4',
    watermark_enabled   SMALLINT      NOT NULL DEFAULT 0 COMMENT '动态水印：0-关，1-开',
    lock_copy           SMALLINT      NOT NULL DEFAULT 0 COMMENT '禁止另存与复制：0-关，1-开',
    siem_audit          SMALLINT      NOT NULL DEFAULT 1 COMMENT 'SIEM 审计推送：0-关，1-开',
    allowed_department_ids VARCHAR(2000)       COMMENT 'L3 允许部门 ID 列表（逗号分隔）',
    allowed_role_ids    VARCHAR(2000)          COMMENT 'L4 允许角色 ID 列表（逗号分隔）',
    is_deleted          SMALLINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    create_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_plugin_file_metadata_code (file_code),
    KEY idx_plugin_file_metadata_uploader (uploader_user_id, is_deleted),
    KEY idx_plugin_file_metadata_biz (biz_type, is_deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='文件元数据';

-- 文件目录树：系统默认目录不可删除；自定义目录可新增/删除
CREATE TABLE IF NOT EXISTS plugin_file_directory (
    id                  BIGINT        NOT NULL COMMENT '主键',
    dir_code            VARCHAR(64)   NOT NULL COMMENT '目录编码（同时作为 bizType）',
    dir_name            VARCHAR(64)   NOT NULL COMMENT '目录显示名称',
    parent_id           BIGINT                 COMMENT '上级目录 ID，空表示根级',
    remark              VARCHAR(512)           COMMENT '用途说明',
    system_builtin      SMALLINT      NOT NULL DEFAULT 0 COMMENT '系统内置：1-不可删除，0-可删除',
    policy_mode         VARCHAR(16)   NOT NULL DEFAULT 'INHERIT' COMMENT '权限策略：INHERIT/CUSTOM',
    access_level        VARCHAR(8)             COMMENT '自定义密级 L1-L4；继承时可为 NULL',
    allowed_department_ids VARCHAR(2000)       COMMENT 'L3 允许部门 ID 列表（逗号分隔）',
    allowed_role_ids    VARCHAR(2000)          COMMENT 'L4 允许角色 ID 列表（逗号分隔）',
    inherit_watermark   SMALLINT      NOT NULL DEFAULT 1 COMMENT '新建文件是否默认继承水印与审计',
    sort_order          INT           NOT NULL DEFAULT 0 COMMENT '同级排序',
    is_deleted          SMALLINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    create_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_plugin_file_directory_code (dir_code),
    KEY idx_plugin_file_directory_parent (parent_id, is_deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='文件目录';
