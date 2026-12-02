package com.mtfm.deadman.component.process.archive;

import java.util.List;

/**
 * 归档快照 Schema v1（冻结结构）。
 *
 * @param schemaVersion 固定为 1
 * @param archivedAt    归档时间
 * @param instance      实例快照
 * @param definition    定义快照
 * @param timeline      任务时间轴
 */
public record ArchiveSnapshotV1(
        int schemaVersion,
        String archivedAt,
        InstanceBlock instance,
        DefinitionBlock definition,
        List<TimelineItem> timeline) {

    /**
     * 实例块。
     *
     * @param id              实例 ID
     * @param bizNo           流水号
     * @param status          终态
     * @param starterUserId   发起人 ID
     * @param starterNickname 发起人昵称
     * @param startedAt       发起时间
     * @param endedAt         结束时间
     * @param formJson        表单 JSON
     */
    public record InstanceBlock(
            String id,
            String bizNo,
            String status,
            String starterUserId,
            String starterNickname,
            String startedAt,
            String endedAt,
            String formJson) {
    }

    /**
     * 定义块。
     *
     * @param id       定义 ID
     * @param defKey   定义键
     * @param version  版本
     * @param title    标题
     * @param category 分类
     * @param urgency  紧急度
     */
    public record DefinitionBlock(
            String id,
            String defKey,
            Integer version,
            String title,
            String category,
            String urgency) {
    }

    /**
     * 时间轴项。
     *
     * @param taskId           任务 ID
     * @param nodeCode         节点编码
     * @param nodeName         节点名称
     * @param assigneeUserId   办理人 ID
     * @param assigneeNickname 办理人昵称
     * @param status           任务状态
     * @param comment          批注
     * @param dueTime          SLA 截止
     * @param completedAt      完成时间
     * @param createTime       创建时间
     */
    public record TimelineItem(
            String taskId,
            String nodeCode,
            String nodeName,
            String assigneeUserId,
            String assigneeNickname,
            String status,
            String comment,
            String dueTime,
            String completedAt,
            String createTime) {
    }
}
