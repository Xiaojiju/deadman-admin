package com.mtfm.deadman.extension.workflow.models.response;

/**
 * 流程表单字段展示视图（已按 ID 解析为可读文案）。
 *
 * @param key          字段键
 * @param label        展示标签
 * @param type         字段类型（与表单编排一致；元数据为 meta）
 * @param displayValue 展示值（部门名/用户昵称/附件名等）
 * @param rawValue     原始值（ID 或枚举码，可选）
 */
public record FlowFormFieldView(
        String key,
        String label,
        String type,
        String displayValue,
        String rawValue) {
}
