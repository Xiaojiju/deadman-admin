package com.mtfm.deadman.extension.workflow.action;

import java.util.Objects;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.entity.FlowInstance;
import com.mtfm.deadman.extension.workflow.entity.FlowTask;
import com.mtfm.deadman.extension.workflow.entity.FlowToken;
import com.mtfm.deadman.extension.workflow.mapper.FlowTaskMapper;
import com.mtfm.deadman.extension.workflow.mapper.FlowTokenMapper;
import com.mtfm.deadman.extension.workflow.runtime.WorkflowEventPublisher;
import com.mtfm.deadman.extension.workflow.runtime.WorkflowInstanceRuntime;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;

import lombok.RequiredArgsConstructor;

/**
 * 任务动作共用：实例行锁、待办校验、事件、计数。
 */
@Component
@RequiredArgsConstructor
public class WorkflowTaskActionSupport {

    private final FlowTaskMapper flowTaskMapper;
    private final FlowTokenMapper flowTokenMapper;
    private final WorkflowInstanceRuntime instanceRuntime;
    private final WorkflowEventPublisher eventPublisher;

    /**
     * 加载并校验为当前办理人的审批 PENDING 任务。
     *
     * @param taskId     任务 ID
     * @param operatorId 操作人
     * @return 任务
     */
    public FlowTask requirePendingApproveTask(Long taskId, Long operatorId) {
        FlowTask task = flowTaskMapper.selectById(taskId);
        if (task == null) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_TASK_NOT_FOUND,
                    "result.WORKFLOW_TASK_NOT_FOUND",
                    "流程任务不存在");
        }
        if (!isApproveTask(task) || !WorkflowStatuses.TASK_PENDING.equals(task.getStatus())) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_TASK_NOT_PENDING,
                    "result.WORKFLOW_TASK_NOT_PENDING",
                    "任务当前状态不可办理");
        }
        if (!Objects.equals(task.getAssigneeUserId(), operatorId)) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_TASK_ASSIGNEE_MISMATCH,
                    "result.WORKFLOW_TASK_ASSIGNEE_MISMATCH",
                    "您不是该任务的办理人");
        }
        return task;
    }

    /**
     * 行锁加载运行中实例，并确认任务节点仍有开放令牌。
     *
     * @param instanceId 实例
     * @param nodeCode   任务节点
     * @return 实例
     */
    public FlowInstance requireRunningOpenNode(Long instanceId, String nodeCode) {
        FlowInstance instance = instanceRuntime.requireForUpdate(instanceId);
        if (!WorkflowStatuses.INSTANCE_RUNNING.equals(instance.getStatus())) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_INSTANCE_NOT_RUNNING,
                    "result.WORKFLOW_INSTANCE_NOT_RUNNING",
                    "流程实例非运行中");
        }
        long open = flowTokenMapper.selectCount(new LambdaQueryWrapper<FlowToken>()
                .eq(FlowToken::getInstanceId, instanceId)
                .eq(FlowToken::getNodeCode, nodeCode)
                .in(FlowToken::getStatus, WorkflowStatuses.TOKEN_WAIT, WorkflowStatuses.TOKEN_ACTIVE));
        if (open < 1) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_TOKEN_MISSING,
                    "result.WORKFLOW_TOKEN_MISSING",
                    "流程令牌缺失或已消费：" + nodeCode,
                    nodeCode);
        }
        return instance;
    }

    /**
     * 同节点某用户审批待办数。
     *
     * @param instanceId 实例
     * @param nodeCode   节点
     * @param userId     用户
     * @return 数量
     */
    public long countApprovePendingForUser(Long instanceId, String nodeCode, Long userId) {
        return flowTaskMapper.selectCount(new LambdaQueryWrapper<FlowTask>()
                .eq(FlowTask::getInstanceId, instanceId)
                .eq(FlowTask::getNodeCode, nodeCode)
                .eq(FlowTask::getAssigneeUserId, userId)
                .and(w -> w.eq(FlowTask::getTaskKind, WorkflowStatuses.TASK_KIND_APPROVE)
                        .or()
                        .isNull(FlowTask::getTaskKind)
                        .or()
                        .eq(FlowTask::getTaskKind, ""))
                .eq(FlowTask::getStatus, WorkflowStatuses.TASK_PENDING));
    }

    /**
     * 是否审批类任务。
     *
     * @param task 任务
     * @return true 审批
     */
    public boolean isApproveTask(FlowTask task) {
        String kind = normalizeTaskKind(task.getTaskKind());
        return WorkflowStatuses.TASK_KIND_APPROVE.equals(kind);
    }

    /**
     * 规范化任务种类。
     *
     * @param raw 原始
     * @return APPROVE/CC
     */
    public String normalizeTaskKind(String raw) {
        if (!StringUtils.hasText(raw)) {
            return WorkflowStatuses.TASK_KIND_APPROVE;
        }
        return raw.trim().toUpperCase();
    }

    /**
     * 任务创建事件。
     *
     * @param instance 实例
     * @param task     任务
     */
    public void fireTaskCreated(FlowInstance instance, FlowTask task) {
        eventPublisher.taskCreated(instance, task);
    }

    /**
     * 任务办结事件。
     *
     * @param instance 实例
     * @param task     任务
     */
    public void fireTaskCompleted(FlowInstance instance, FlowTask task) {
        eventPublisher.taskCompleted(instance, task);
    }

    /**
     * 任务 Mapper（动作落库）。
     *
     * @return mapper
     */
    public FlowTaskMapper tasks() {
        return flowTaskMapper;
    }
}
