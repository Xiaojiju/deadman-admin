package com.mtfm.deadman.extension.workflow.models.response;

import java.time.LocalDateTime;

/**
 * 流程定义列表项。
 *
 * @param id          主键
 * @param defKey      定义键
 * @param version     版本
 * @param status      状态
 * @param title       标题
 * @param category    分类
 * @param urgency     紧急度
 * @param publishedAt 发布时间
 * @param createTime  创建时间
 * @param updateTime  更新时间
 */
public record FlowDefinitionSummaryResponse(
        Long id,
        String defKey,
        Integer version,
        String status,
        String title,
        String category,
        String urgency,
        LocalDateTime publishedAt,
        LocalDateTime createTime,
        LocalDateTime updateTime) {
}
