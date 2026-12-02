package com.mtfm.deadman.extension.workflow.action;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.models.request.CcTaskRequest;
import com.mtfm.deadman.extension.workflow.entity.FlowInstance;
import com.mtfm.deadman.extension.workflow.entity.FlowTask;
import com.mtfm.deadman.extension.workflow.spi.TaskAction;
import com.mtfm.deadman.extension.workflow.spi.TaskActionContext;
import com.mtfm.deadman.extension.workflow.spi.TaskActionResult;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;

import lombok.RequiredArgsConstructor;

/**
 * 抄送：同节点插入 CC_UNREAD，不推进。
 */
@Component
@RequiredArgsConstructor
public class CcTaskAction implements TaskAction {

    private final WorkflowTaskActionSupport support;

    @Override
    public String action() {
        return WorkflowStatuses.TASK_ACTION_CC;
    }

    @Override
    public TaskActionResult execute(TaskActionContext context) {
        return doExecute(context.taskId(), (CcTaskRequest) context.payload(), context.operatorId());
    }

    /**
     * 执行抄送。
     *
     * @param taskId     源审批任务
     * @param request    被抄送人
     * @param operatorId 当前办理人
     * @return 动作结果
     */
    public TaskActionResult doExecute(Long taskId, CcTaskRequest request, Long operatorId) {
        FlowTask task = support.requirePendingApproveTask(taskId, operatorId);
        FlowInstance instance = support.requireRunningOpenNode(task.getInstanceId(), task.getNodeCode());
        List<Long> targets = parseCcTargets(request == null ? null : request.userIds(), operatorId);
        String comment = request == null ? null : request.comment();
        for (Long targetUserId : targets) {
            long exists = support.tasks().selectCount(new LambdaQueryWrapper<FlowTask>()
                    .eq(FlowTask::getInstanceId, task.getInstanceId())
                    .eq(FlowTask::getNodeCode, task.getNodeCode())
                    .eq(FlowTask::getAssigneeUserId, targetUserId)
                    .eq(FlowTask::getTaskKind, WorkflowStatuses.TASK_KIND_CC));
            if (exists > 0) {
                continue;
            }
            FlowTask cc = FlowTask.builder()
                    .instanceId(task.getInstanceId())
                    .nodeCode(task.getNodeCode())
                    .nodeName(task.getNodeName())
                    .assigneeUserId(targetUserId)
                    .taskKind(WorkflowStatuses.TASK_KIND_CC)
                    .status(WorkflowStatuses.TASK_CC_UNREAD)
                    .commentText(comment)
                    .build();
            support.tasks().insert(cc);
            support.fireTaskCreated(instance, cc);
        }
        return new TaskActionResult.InstanceId(instance.getId());
    }

    private static List<Long> parseCcTargets(List<String> rawIds, Long operatorId) {
        if (rawIds == null || rawIds.isEmpty()) {
            throw ccTargetInvalid("抄送人列表不能为空");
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
                throw ccTargetInvalid("抄送人 ID 非法");
            }
            if (Objects.equals(id, operatorId)) {
                throw ccTargetInvalid("不能抄送给自己");
            }
            if (seen.add(id)) {
                targets.add(id);
            }
        }
        if (targets.isEmpty()) {
            throw ccTargetInvalid("抄送人列表不能为空");
        }
        return targets;
    }

    private static BusinessException ccTargetInvalid(String detail) {
        return new BusinessException(
                WorkflowErrorCodes.WORKFLOW_CC_TARGET_INVALID,
                "result.WORKFLOW_CC_TARGET_INVALID",
                "抄送目标无效：" + detail,
                detail);
    }
}
