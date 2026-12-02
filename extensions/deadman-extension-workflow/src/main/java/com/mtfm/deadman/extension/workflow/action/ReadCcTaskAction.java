package com.mtfm.deadman.extension.workflow.action;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.entity.FlowDefinition;
import com.mtfm.deadman.extension.workflow.entity.FlowInstance;
import com.mtfm.deadman.extension.workflow.entity.FlowTask;
import com.mtfm.deadman.extension.workflow.service.WorkflowDefinitionService;
import com.mtfm.deadman.extension.workflow.service.WorkflowQueryService;
import com.mtfm.deadman.extension.workflow.spi.TaskAction;
import com.mtfm.deadman.extension.workflow.spi.TaskActionContext;
import com.mtfm.deadman.extension.workflow.spi.TaskActionResult;
import com.mtfm.deadman.extension.workflow.spi.WorkflowDisplayEnricher;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;
import com.mtfm.deadman.extension.workflow.models.response.FlowTaskResponse;

import lombok.RequiredArgsConstructor;

/**
 * 抄送已阅动作。
 */
@Component
@RequiredArgsConstructor
public class ReadCcTaskAction implements TaskAction {

    public static final String ACTION = "CC_READ";

    private final WorkflowTaskActionSupport support;
    private final WorkflowDefinitionService definitionService;
    private final WorkflowQueryService workflowQueryService;
    private final WorkflowDisplayEnricher displayEnricher;

    @Override
    public String action() {
        return ACTION;
    }

    @Override
    public TaskActionResult execute(TaskActionContext context) {
        return doExecute(context.taskId(), context.operatorId());
    }

    /**
     * 标已阅。
     *
     * @param taskId     抄送任务
     * @param operatorId 当前用户
     * @return 动作结果
     */
    public TaskActionResult doExecute(Long taskId, Long operatorId) {
        FlowTask task = support.tasks().selectById(taskId);
        if (task == null) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_TASK_NOT_FOUND,
                    "result.WORKFLOW_TASK_NOT_FOUND",
                    "流程任务不存在");
        }
        String kind = StringUtils.hasText(task.getTaskKind())
                ? task.getTaskKind().trim().toUpperCase()
                : WorkflowStatuses.TASK_KIND_APPROVE;
        if (!WorkflowStatuses.TASK_KIND_CC.equals(kind)) {
            throw ccTaskInvalid("仅抄送任务可标已阅");
        }
        if (!Objects.equals(task.getAssigneeUserId(), operatorId)) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_TASK_ASSIGNEE_MISMATCH,
                    "result.WORKFLOW_TASK_ASSIGNEE_MISMATCH",
                    "您不是该任务的办理人");
        }
        if (!WorkflowStatuses.TASK_CC_UNREAD.equals(task.getStatus())) {
            throw ccTaskInvalid("抄送已阅或状态不可操作");
        }
        task.setStatus(WorkflowStatuses.TASK_CC_READ);
        task.setCompletedAt(LocalDateTime.now());
        support.tasks().updateById(task);
        FlowInstance instance = workflowQueryService.requireInstance(task.getInstanceId());
        FlowDefinition definition = definitionService.requireDefinitionPublic(instance.getDefinitionId());
        Map<Long, String> nicknames = displayEnricher.nicknamesByIds(List.of(operatorId));
        FlowTaskResponse taskResponse =
                workflowQueryService.toTaskResponse(task, instance, definition.getTitle(), nicknames);
        return new TaskActionResult.TaskView(taskResponse);
    }

    private static BusinessException ccTaskInvalid(String detail) {
        return new BusinessException(
                WorkflowErrorCodes.WORKFLOW_CC_TASK_INVALID,
                "result.WORKFLOW_CC_TASK_INVALID",
                "抄送任务不可操作：" + detail,
                detail);
    }
}
