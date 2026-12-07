-- 流程定义追加表单编排 Schema（UI 动态表单，不参与引擎流转语意）
ALTER TABLE flow_definition
    ADD COLUMN form_schema_json LONGTEXT NULL COMMENT '表单编排 Schema JSON（字段 label/key/控件/系统控件）' AFTER dsl_json;
