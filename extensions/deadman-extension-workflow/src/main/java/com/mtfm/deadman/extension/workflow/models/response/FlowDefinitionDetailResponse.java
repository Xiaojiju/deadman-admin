package com.mtfm.deadman.extension.workflow.models.response;

import java.time.LocalDateTime;

import com.mtfm.deadman.extension.workflow.dsl.WorkflowDsl;

/**
 * 流程定义详情（含 DSL）。
 *
 * @param id             主键
 * @param defKey         定义键
 * @param version        版本
 * @param status         状态
 * @param title          标题
 * @param category       分类
 * @param urgency        紧急度
 * @param dsl            画布 DSL
 * @param formSchemaJson 表单编排 Schema JSON
 * @param publishedAt    发布时间
 * @param createTime     创建时间
 * @param updateTime     更新时间
 */
public record FlowDefinitionDetailResponse(
        Long id,
        String defKey,
        Integer version,
        String status,
        String title,
        String category,
        String urgency,
        WorkflowDsl dsl,
        String formSchemaJson,
        LocalDateTime publishedAt,
        LocalDateTime createTime,
        LocalDateTime updateTime) {
}
