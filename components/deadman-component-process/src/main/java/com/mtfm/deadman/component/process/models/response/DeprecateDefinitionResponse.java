package com.mtfm.deadman.component.process.models.response;

/**
 * 流程定义下线结果。
 *
 * @param id                     已下线的定义 ID
 * @param status                 下线后状态，固定为 DEPRECATED
 * @param strategy               实际执行的策略：SMOOTH / MIGRATE
 * @param runningInstanceCount   下线时该版本的运行中实例数
 * @param migratedInstanceCount  已改绑到目标版本的实例数；平滑过渡为 0
 * @param targetDefinitionId     迁移目标定义 ID；平滑过渡为 null
 */
public record DeprecateDefinitionResponse(
        Long id,
        String status,
        String strategy,
        long runningInstanceCount,
        long migratedInstanceCount,
        Long targetDefinitionId) {
}
