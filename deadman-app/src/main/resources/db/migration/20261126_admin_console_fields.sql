-- Apply once to an existing database before upgrading the server. Fresh installations use db/schema.sql.
ALTER TABLE user_base
    ADD COLUMN last_login_time TIMESTAMP NULL COMMENT '最后登录时间',
    ADD COLUMN last_login_ip VARCHAR(64) NULL COMMENT '最后登录节点 IP';

ALTER TABLE sys_department
    ADD COLUMN phone VARCHAR(32) NULL COMMENT '部门电话';

ALTER TABLE sys_notification
    ADD COLUMN category VARCHAR(16) NULL COMMENT '消息类别：notice-公告 todo-待办',
    ADD COLUMN priority VARCHAR(16) NULL COMMENT '紧急程度：normal-普通 urgent-紧急';
