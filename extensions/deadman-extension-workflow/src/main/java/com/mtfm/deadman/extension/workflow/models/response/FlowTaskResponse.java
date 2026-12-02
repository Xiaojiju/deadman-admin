package com.mtfm.deadman.extension.workflow.models.response;

import java.time.LocalDateTime;

/**
 * 流程任务视图。
 *
 * @param id               任务 ID
 * @param instanceId       实例 ID
 * @param bizNo            业务流水号
 * @param defKey           定义键
 * @param defTitle         流程标题
 * @param nodeCode         节点编码
 * @param nodeName         节点名称
 * @param taskKind         任务种类 APPROVE/CC
 * @param sourceTaskId     加签来源任务 ID（可空）
 * @param status           任务状态
 * @param assigneeUserId   办理人/被抄送人 ID
 * @param assigneeNickname 昵称（可空，由桥接补全）
 * @param commentText      批注
 * @param dueTime          SLA 截止
 * @param completedAt      完成/已阅时间
 * @param createTime       创建时间
 */
public record FlowTaskResponse(
        Long id,
        Long instanceId,
        String bizNo,
        String defKey,
        String defTitle,
        String nodeCode,
        String nodeName,
        String taskKind,
        Long sourceTaskId,
        String status,
        Long assigneeUserId,
        String assigneeNickname,
        String commentText,
        LocalDateTime dueTime,
        LocalDateTime completedAt,
        LocalDateTime createTime) {
}
