package com.mtfm.deadman.component.process.models.response;

import java.time.LocalDateTime;
import java.util.List;

import com.mtfm.deadman.extension.workflow.models.response.FlowFormFieldView;

/**
 * 流程归档详情（含冻结快照）。
 *
 * @param id              归档 ID
 * @param instanceId      原实例 ID
 * @param bizNo           流水号
 * @param definitionId    定义 ID
 * @param defKey          定义键
 * @param defVersion      定义版本
 * @param status          终态
 * @param starterUserId   发起人
 * @param starterNickname 发起人昵称
 * @param schemaVersion   Schema 版本
 * @param archivedAt      归档时间
 * @param snapshot        按 schemaVersion 路由后的快照对象（当前为 v1）
 * @param snapshotJson    原始 JSON
 * @param formFields      表单展示字段（按 ID 解析，便于前端直接展示）
 */
public record FlowArchiveDetailResponse(
        Long id,
        Long instanceId,
        String bizNo,
        Long definitionId,
        String defKey,
        Integer defVersion,
        String status,
        Long starterUserId,
        String starterNickname,
        Integer schemaVersion,
        LocalDateTime archivedAt,
        Object snapshot,
        String snapshotJson,
        List<FlowFormFieldView> formFields) {
}
