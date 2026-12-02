-- 变量 / 出站幂等唯一键（空 node_code / token_key 归一为空串）
UPDATE flow_var SET node_code = '' WHERE node_code IS NULL;
UPDATE flow_outbox SET token_key = '' WHERE token_key IS NULL;

ALTER TABLE flow_var
    ADD UNIQUE KEY uk_flow_var_key (instance_id, scope, var_key, node_code, is_deleted);

ALTER TABLE flow_outbox
    ADD UNIQUE KEY uk_flow_outbox_idem (instance_id, node_code, token_key, is_deleted);
