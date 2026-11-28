-- Apply once to an existing database before upgrading the server. Fresh installations use db/schema.sql.
ALTER TABLE sys_department
    ADD COLUMN kind VARCHAR(16),
    ADD COLUMN category VARCHAR(64),
    ADD COLUMN alias VARCHAR(128),
    ADD COLUMN english_name VARCHAR(128),
    ADD COLUMN description VARCHAR(500),
    ADD COLUMN capacity INT,
    ADD COLUMN manager_user_id BIGINT;

ALTER TABLE sys_position
    ADD COLUMN grade VARCHAR(2),
    ADD COLUMN capacity INT,
    ADD COLUMN description VARCHAR(300);

ALTER TABLE sys_notification
    MODIFY COLUMN content MEDIUMTEXT NOT NULL COMMENT '正文',
    ADD COLUMN structured_content LONGTEXT;

CREATE TABLE IF NOT EXISTS sys_admin_change (
    id BIGINT NOT NULL PRIMARY KEY,
    resource_type VARCHAR(24) NOT NULL,
    resource_name VARCHAR(128) NOT NULL,
    resource_code VARCHAR(64) NOT NULL,
    actor VARCHAR(128) NOT NULL,
    ip VARCHAR(64),
    client VARCHAR(512),
    action VARCHAR(64) NOT NULL,
    changes_json TEXT NOT NULL,
    create_time TIMESTAMP NOT NULL
);

ALTER TABLE sys_user_department ADD COLUMN member_tag VARCHAR(32);
