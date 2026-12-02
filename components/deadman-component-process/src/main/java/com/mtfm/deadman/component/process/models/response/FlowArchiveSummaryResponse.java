package com.mtfm.deadman.component.process.models.response;

import java.time.LocalDateTime;

/**
 * 流程归档列表项。
 *
 * @param id             归档 ID
 * @param instanceId     原实例 ID
 * @param bizNo          流水号
 * @param defKey         定义键
 * @param defVersion     定义版本
 * @param defTitle       流程标题（来自快照，可空）
 * @param status         终态
 * @param starterUserId  发起人
 * @param starterNickname 发起人昵称
 * @param schemaVersion  Schema 版本
 * @param archivedAt     归档时间
 */
public record FlowArchiveSummaryResponse(
        Long id,
        Long instanceId,
        String bizNo,
        String defKey,
        Integer defVersion,
        String defTitle,
        String status,
        Long starterUserId,
        String starterNickname,
        Integer schemaVersion,
        LocalDateTime archivedAt) {
}
