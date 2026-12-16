package com.mtfm.deadman.component.process.models.response;

/**
 * 当前用户待办任务统计。
 *
 * @param pendingCount 待办（PENDING）数量
 * @param urgentCount  紧急待办数量（当前未建模时为 0）
 */
public record ProcessTaskMineStatsResponse(long pendingCount, long urgentCount) {
}
