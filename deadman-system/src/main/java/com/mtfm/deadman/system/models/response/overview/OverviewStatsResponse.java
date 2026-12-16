package com.mtfm.deadman.system.models.response.overview;

/**
 * 系统概览聚合统计（避免前端全量拉列表再计数）。
 *
 * @param userTotal      用户总数
 * @param userActive     启用用户数
 * @param userDisabled   停用用户数
 * @param deptTotal      部门总数
 * @param roleTotal      角色总数
 * @param roleBuiltin    内置角色数
 * @param roleCustom     自定义角色数
 */
public record OverviewStatsResponse(
        long userTotal,
        long userActive,
        long userDisabled,
        long deptTotal,
        long roleTotal,
        long roleBuiltin,
        long roleCustom) {
}
