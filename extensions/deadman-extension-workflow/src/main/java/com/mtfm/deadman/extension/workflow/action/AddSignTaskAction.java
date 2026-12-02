package com.mtfm.deadman.extension.workflow.action;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.models.request.AddSignTaskRequest;
import com.mtfm.deadman.extension.workflow.entity.FlowDefNode;
import com.mtfm.deadman.extension.workflow.entity.FlowInstance;
import com.mtfm.deadman.extension.workflow.entity.FlowTask;
import com.mtfm.deadman.extension.workflow.runtime.WorkflowApproveTaskFactory;
import com.mtfm.deadman.extension.workflow.service.WorkflowDefinitionService;
import com.mtfm.deadman.extension.workflow.spi.TaskAction;
import com.mtfm.deadman.extension.workflow.spi.TaskActionContext;
import com.mtfm.deadman.extension.workflow.spi.TaskActionResult;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;

import lombok.RequiredArgsConstructor;

/**
 * 后加签：同节点插入审批 PENDING，当前办理人保持待办。
 */
@Component
@RequiredArgsConstructor
public class AddSignTaskAction implements TaskAction {

    private final WorkflowTaskActionSupport support;
    private final WorkflowDefinitionService definitionService;

    @Override
    public String action() {
        return WorkflowStatuses.TASK_ACTION_ADD_SIGN;
    }

    @Override
    public TaskActionResult execute(TaskActionContext context) {
        return doExecute(context.taskId(), (AddSignTaskRequest) context.payload(), context.operatorId());
    }

    /**
     * 执行加签。
     *
     * @param taskId     源任务
     * @param request    加签人
     * @param operatorId 当前办理人
     * @return 动作结果
     */
    public TaskActionResult doExecute(Long taskId, AddSignTaskRequest request, Long operatorId) {
        FlowTask task = support.requirePendingApproveTask(taskId, operatorId);
        FlowInstance instance = support.requireRunningOpenNode(task.getInstanceId(), task.getNodeCode());
        // 持实例行锁后重读，确认源任务仍为本人 PENDING
        task = support.requirePendingApproveTask(taskId, operatorId);
        List<FlowDefNode> nodes = definitionService.listNodes(instance.getDefinitionId());
        Map<String, FlowDefNode> nodeMap = nodes.stream()
                .collect(Collectors.toMap(FlowDefNode::getNodeCode, Function.identity(), (a, b) -> a));
        FlowDefNode currentNode = nodeMap.get(task.getNodeCode());
        if (WorkflowStatuses.APPROVE_MODE_ANY.equals(
                WorkflowApproveTaskFactory.resolveApproveMode(currentNode))) {
            throw addSignTargetInvalid("或签节点不支持加签");
        }
        List<Long> targets = parseAddSignTargets(request == null ? null : request.userIds(), operatorId);
        String comment = request == null ? null : request.comment();
        for (Long targetUserId : targets) {
            long exists = support.countApprovePendingForUser(
                    task.getInstanceId(), task.getNodeCode(), targetUserId);
            if (exists > 0) {
                throw addSignTargetInvalid("目标用户在该节点已有审批待办");
            }
            FlowTask signed = FlowTask.builder()
                    .instanceId(task.getInstanceId())
                    .nodeCode(task.getNodeCode())
                    .nodeName(task.getNodeName())
                    .assigneeUserId(targetUserId)
                    .taskKind(WorkflowStatuses.TASK_KIND_APPROVE)
                    .sourceTaskId(task.getId())
                    .status(WorkflowStatuses.TASK_PENDING)
                    .commentText(comment)
                    .dueTime(task.getDueTime())
                    .build();
            support.tasks().insert(signed);
            support.fireTaskCreated(instance, signed);
        }
        // 再次确认源任务仍 PENDING（办结竞态）
        FlowTask still = support.tasks().selectById(taskId);
        if (still == null
                || !WorkflowStatuses.TASK_PENDING.equals(still.getStatus())
                || !Objects.equals(still.getAssigneeUserId(), operatorId)) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_TASK_NOT_PENDING,
                    "result.WORKFLOW_TASK_NOT_PENDING",
                    "任务当前状态不可办理");
        }
        return new TaskActionResult.InstanceId(instance.getId());
    }

    private static List<Long> parseAddSignTargets(List<String> rawIds, Long operatorId) {
        if (rawIds == null || rawIds.isEmpty()) {
            throw addSignTargetInvalid("加签人列表不能为空");
        }
        List<Long> targets = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (String raw : rawIds) {
            if (!StringUtils.hasText(raw)) {
                continue;
            }
            Long id;
            try {
                id = Long.parseLong(raw.trim());
            } catch (NumberFormatException ex) {
                throw addSignTargetInvalid("加签人 ID 非法");
            }
            if (Objects.equals(id, operatorId)) {
                throw addSignTargetInvalid("不能加签给自己");
            }
            if (seen.add(id)) {
                targets.add(id);
            }
        }
        if (targets.isEmpty()) {
            throw addSignTargetInvalid("加签人列表不能为空");
        }
        return targets;
    }

    private static BusinessException addSignTargetInvalid(String detail) {
        return new BusinessException(
                WorkflowErrorCodes.WORKFLOW_ADD_SIGN_TARGET_INVALID,
                "result.WORKFLOW_ADD_SIGN_TARGET_INVALID",
                "加签目标无效：" + detail,
                detail);
    }
}
