package com.mtfm.deadman.extension.workflow.action;

import java.time.LocalDateTime;
import java.util.Objects;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.models.request.TransferTaskRequest;
import com.mtfm.deadman.extension.workflow.entity.FlowInstance;
import com.mtfm.deadman.extension.workflow.entity.FlowTask;
import com.mtfm.deadman.extension.workflow.spi.TaskAction;
import com.mtfm.deadman.extension.workflow.spi.TaskActionContext;
import com.mtfm.deadman.extension.workflow.spi.TaskActionResult;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;

import lombok.RequiredArgsConstructor;

/**
 * 转办：原 PENDING → TRANSFERRED，同节点新建目标 PENDING。
 */
@Component
@RequiredArgsConstructor
public class TransferTaskAction implements TaskAction {

    private final WorkflowTaskActionSupport support;

    @Override
    public String action() {
        return WorkflowStatuses.TASK_ACTION_TRANSFER;
    }

    @Override
    public TaskActionResult execute(TaskActionContext context) {
        return doExecute(
                context.taskId(),
                (TransferTaskRequest) context.payload(),
                context.operatorId());
    }

    /**
     * 执行转办。
     *
     * @param taskId     源任务
     * @param request    目标与说明
     * @param operatorId 当前办理人
     * @return 动作结果
     */
    public TaskActionResult doExecute(Long taskId, TransferTaskRequest request, Long operatorId) {
        FlowTask task = support.requirePendingApproveTask(taskId, operatorId);
        FlowInstance instance = support.requireRunningOpenNode(task.getInstanceId(), task.getNodeCode());
        // 持实例行锁后重读，避免与办结竞态
        task = support.requirePendingApproveTask(taskId, operatorId);
        Long targetUserId = parseTransferTarget(request == null ? null : request.targetUserId());
        if (Objects.equals(targetUserId, operatorId)) {
            throw transferTargetInvalid("不能转办给自己");
        }
        if (support.countApprovePendingForUser(task.getInstanceId(), task.getNodeCode(), targetUserId) > 0) {
            throw transferTargetInvalid("目标用户在该节点已有待办");
        }
        LocalDateTime now = LocalDateTime.now();
        String comment = request == null ? null : request.comment();
        int cas = support.tasks()
                .casPendingStatus(taskId, WorkflowStatuses.TASK_TRANSFERRED, comment, now);
        if (cas == 0) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_TASK_NOT_PENDING,
                    "result.WORKFLOW_TASK_NOT_PENDING",
                    "任务当前状态不可办理");
        }
        task.setStatus(WorkflowStatuses.TASK_TRANSFERRED);
        task.setCommentText(comment);
        task.setCompletedAt(now);
        support.fireTaskCompleted(instance, task);

        FlowTask next = FlowTask.builder()
                .instanceId(task.getInstanceId())
                .nodeCode(task.getNodeCode())
                .nodeName(task.getNodeName())
                .assigneeUserId(targetUserId)
                .taskKind(WorkflowStatuses.TASK_KIND_APPROVE)
                .sourceTaskId(task.getSourceTaskId())
                .status(WorkflowStatuses.TASK_PENDING)
                .dueTime(task.getDueTime())
                .build();
        support.tasks().insert(next);
        support.fireTaskCreated(instance, next);
        return new TaskActionResult.InstanceId(instance.getId());
    }

    private static Long parseTransferTarget(String raw) {
        if (!StringUtils.hasText(raw)) {
            throw transferTargetInvalid("目标用户不能为空");
        }
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException ex) {
            throw transferTargetInvalid("目标用户 ID 非法");
        }
    }

    private static BusinessException transferTargetInvalid(String detail) {
        return new BusinessException(
                WorkflowErrorCodes.WORKFLOW_TRANSFER_TARGET_INVALID,
                "result.WORKFLOW_TRANSFER_TARGET_INVALID",
                "转办目标无效：" + detail,
                detail);
    }
}
