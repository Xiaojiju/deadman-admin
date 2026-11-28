-- Apply once to an existing database before upgrading the server. Fresh installations use db/schema.sql.
ALTER TABLE sys_dict_group
    ADD COLUMN system_builtin SMALLINT NOT NULL DEFAULT 0 COMMENT '是否系统预设：0-自定义 1-系统预设（不可编辑/删除）' AFTER status;
