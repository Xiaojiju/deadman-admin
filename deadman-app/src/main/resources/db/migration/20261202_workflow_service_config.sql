-- 流程定义节点配置：SERVICE Webhook 等扩展字段
ALTER TABLE flow_def_node
    ADD COLUMN config_json LONGTEXT NULL COMMENT '节点配置 JSON；SERVICE: {url,method,timeoutMs}' AFTER approve_mode;
