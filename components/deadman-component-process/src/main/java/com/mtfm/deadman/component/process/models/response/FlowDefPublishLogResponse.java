package com.mtfm.deadman.component.process.models.response;

import java.time.LocalDateTime;
import java.util.List;

import com.mtfm.deadman.component.process.publish.FlowDefSemanticChange;

/**
 * 流程发布审计条目。
 *
 * @param id           主键
 * @param defKey       定义键
 * @param definitionId 发布后定义 ID
 * @param fromVersion  上一版本
 * @param toVersion    本次版本
 * @param actorUserId  操作人
 * @param changes      语义变更
 * @param createTime   时间
 */
public record FlowDefPublishLogResponse(
        Long id,
        String defKey,
        Long definitionId,
        Integer fromVersion,
        Integer toVersion,
        Long actorUserId,
        List<FlowDefSemanticChange> changes,
        LocalDateTime createTime) {
}
