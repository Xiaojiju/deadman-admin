package com.mtfm.deadman.component.process.archive;

import java.util.List;

/**
 * 归档快照 Schema v2：在 v1 基础上增加变量块，便于追溯 SERVICE 输出。
 *
 * @param schemaVersion 固定为 2
 * @param archivedAt    归档时间
 * @param instance      实例快照
 * @param definition    定义快照
 * @param timeline      任务时间轴
 * @param variables     流程变量快照
 */
public record ArchiveSnapshotV2(
        int schemaVersion,
        String archivedAt,
        ArchiveSnapshotV1.InstanceBlock instance,
        ArchiveSnapshotV1.DefinitionBlock definition,
        List<ArchiveSnapshotV1.TimelineItem> timeline,
        List<VariableItem> variables) {

    /**
     * 变量项。
     *
     * @param scope    作用域 INSTANCE/NODE
     * @param nodeCode 节点编码（INSTANCE 可空）
     * @param key      变量键
     * @param value    变量值
     */
    public record VariableItem(String scope, String nodeCode, String key, String value) {
    }
}
