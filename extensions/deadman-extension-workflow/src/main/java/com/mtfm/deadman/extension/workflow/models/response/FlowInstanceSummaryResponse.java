package com.mtfm.deadman.extension.workflow.models.response;

import java.time.LocalDateTime;

/**
 * 流程实例列表项。
 *
 * @param id              实例 ID
 * @param bizNo           业务流水号
 * @param defKey          定义键
 * @param defTitle        流程标题
 * @param status          实例状态
 * @param starterUserId   发起人 ID
 * @param starterNickname 发起人昵称
 * @param startedAt       发起时间
 * @param endedAt         结束时间
 */
public record FlowInstanceSummaryResponse(
        Long id,
        String bizNo,
        String defKey,
        String defTitle,
        String status,
        Long starterUserId,
        String starterNickname,
        LocalDateTime startedAt,
        LocalDateTime endedAt) {
}
