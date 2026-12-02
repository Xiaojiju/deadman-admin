package com.mtfm.deadman.extension.workflow.runtime;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.entity.FlowInstance;
import com.mtfm.deadman.extension.workflow.entity.FlowTask;
import com.mtfm.deadman.extension.workflow.mapper.FlowInstanceMapper;
import com.mtfm.deadman.extension.workflow.mapper.FlowTaskMapper;
import com.mtfm.deadman.extension.workflow.spi.ExecutionScope;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;

import lombok.RequiredArgsConstructor;

/**
 * 运行实例门面：行锁加载、持久化、令牌/变量/出站等实例态读写。
 * <p>推进引擎只编排，不直接碰 Mapper。
 */
@Component
@RequiredArgsConstructor
public class WorkflowInstanceRuntime {

    private final FlowInstanceMapper flowInstanceMapper;
    private final FlowTaskMapper flowTaskMapper;
    private final FlowTokenService flowTokenService;
    private final FlowVarService flowVarService;
    private final WorkflowOutboxService workflowOutboxService;

    /**
     * 行锁加载实例。
     *
     * @param instanceId 实例
     * @return 实例
     */
    public FlowInstance requireForUpdate(Long instanceId) {
        FlowInstance instance = flowInstanceMapper.selectOne(new LambdaQueryWrapper<FlowInstance>()
                .eq(FlowInstance::getId, instanceId)
                .last("FOR UPDATE"));
        if (instance == null) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_INSTANCE_NOT_FOUND,
                    "result.WORKFLOW_INSTANCE_NOT_FOUND",
                    "流程实例不存在");
        }
        return instance;
    }

    /**
     * 持久化实例当前字段。
     *
     * @param instance 实例
     */
    public void save(FlowInstance instance) {
        flowInstanceMapper.updateById(instance);
    }

    /**
     * 停靠当前节点并落库。
     *
     * @param instance 实例
     * @param nodeCode 节点
     */
    public void parkAt(FlowInstance instance, String nodeCode) {
        instance.setCurrentNodeCode(nodeCode);
        save(instance);
    }

    /**
     * 标记完成并落库。
     *
     * @param instance 实例
     * @param now      结束时间
     */
    public void markCompleted(FlowInstance instance, LocalDateTime now) {
        instance.setStatus(WorkflowStatuses.INSTANCE_COMPLETED);
        instance.setEndedAt(now);
        save(instance);
    }

    /**
     * 标记驳回并落库。
     *
     * @param instance 实例
     * @param now      结束时间
     */
    public void markRejected(FlowInstance instance, LocalDateTime now) {
        instance.setStatus(WorkflowStatuses.INSTANCE_REJECTED);
        instance.setEndedAt(now);
        save(instance);
    }

    /**
     * 汇合等待时的 current 提示节点。
     *
     * @param instance     实例
     * @param fallbackNode 回退节点
     * @param release      汇合结果
     */
    public void parkJoinHint(FlowInstance instance, String fallbackNode, FlowTokenService.JoinRelease release) {
        if (StringUtils.hasText(release.forkNode())) {
            instance.setCurrentNodeCode(release.forkNode());
        } else if (StringUtils.hasText(release.joinNode())) {
            instance.setCurrentNodeCode(release.joinNode());
        } else {
            instance.setCurrentNodeCode(fallbackNode);
        }
        save(instance);
    }

    /**
     * 令牌落到节点。
     *
     * @param instance 实例
     * @param scope    域
     * @param nodeCode 节点
     */
    public void tokenArrive(FlowInstance instance, ExecutionScope scope, String nodeCode) {
        flowTokenService.arrive(instance.getId(), scope, nodeCode);
    }

    /**
     * ACTIVE → WAIT。
     *
     * @param instance 实例
     * @param scope    域
     */
    public void tokenMarkWait(FlowInstance instance, ExecutionScope scope) {
        flowTokenService.markWait(instance.getId(), scope);
    }

    /**
     * 消费 ACTIVE。
     *
     * @param instance 实例
     * @param scope    域
     */
    public void tokenConsumeActive(FlowInstance instance, ExecutionScope scope) {
        flowTokenService.consumeActive(instance.getId(), scope);
    }

    /**
     * 分叉。
     *
     * @param instance    实例
     * @param scope       域
     * @param branchCodes 分支
     * @param joinCode    汇合
     */
    public void tokenFork(
            FlowInstance instance, ExecutionScope scope, java.util.List<String> branchCodes, String joinCode) {
        flowTokenService.fork(instance.getId(), scope, branchCodes, joinCode);
    }

    /**
     * 取消开放令牌。
     *
     * @param instance 实例
     */
    public void tokenCancelOpen(FlowInstance instance) {
        flowTokenService.cancelOpen(instance.getId());
    }

    /**
     * 办结 WAIT。
     *
     * @param instance 实例
     * @param nodeCode 节点
     * @param tokenKey 令牌键（可空）
     * @return 汇合结果
     */
    public FlowTokenService.JoinRelease tokenReleaseWait(FlowInstance instance, String nodeCode, String tokenKey) {
        return flowTokenService.releaseWaitAtNode(instance.getId(), nodeCode, tokenKey);
    }

    /**
     * 退回重提令牌迁徙。
     *
     * @param instance 实例
     * @param fromNode 源
     * @param toNode   目标
     * @return 新域
     */
    public ExecutionScope tokenRelocateAfterReject(FlowInstance instance, String fromNode, String toNode) {
        return flowTokenService.relocateAfterReject(instance.getId(), fromNode, toNode);
    }

    /**
     * 条件变量命名空间。
     *
     * @param instance 实例
     * @return vars
     */
    public Map<String, Object> conditionVars(FlowInstance instance) {
        return flowVarService.conditionVars(instance.getId());
    }

    /**
     * 写入服务响应变量。
     *
     * @param instance     实例
     * @param nodeCode     节点
     * @param responseBody 响应
     * @param outputAs     输出键
     * @param outputPath   路径
     */
    public void writeServiceResponse(
            FlowInstance instance, String nodeCode, String responseBody, String outputAs, String outputPath) {
        flowVarService.writeServiceResponse(instance.getId(), nodeCode, responseBody, outputAs, outputPath);
    }

    /**
     * 作废未完成出站。
     *
     * @param instance 实例
     * @param reason   原因
     */
    public void cancelOpenOutbox(FlowInstance instance, String reason) {
        workflowOutboxService.cancelOpenForInstance(instance.getId(), reason);
    }

    /**
     * 按 ID 读取任务。
     *
     * @param taskId 任务
     * @return 任务；不存在则 null
     */
    public FlowTask findTask(Long taskId) {
        return flowTaskMapper.selectById(taskId);
    }

    /**
     * 校验并 CAS 办结审批 PENDING 任务。
     *
     * @param taskId     任务
     * @param operatorId 办理人
     * @param decision   决策状态
     * @param comment    批注
     * @param now        完成时间
     * @return 办结后的任务快照
     */
    public FlowTask completeApproveTaskCas(
            Long taskId, Long operatorId, String decision, String comment, LocalDateTime now) {
        FlowTask task = flowTaskMapper.selectById(taskId);
        if (task == null) {
            throw taskNotFound();
        }
        if (!isApproveTask(task) || !WorkflowStatuses.TASK_PENDING.equals(task.getStatus())) {
            throw taskNotPending();
        }
        if (!Objects.equals(task.getAssigneeUserId(), operatorId)) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_TASK_ASSIGNEE_MISMATCH,
                    "result.WORKFLOW_TASK_ASSIGNEE_MISMATCH",
                    "您不是该任务的办理人");
        }
        int cas = flowTaskMapper.update(
                null,
                new LambdaUpdateWrapper<FlowTask>()
                        .eq(FlowTask::getId, taskId)
                        .eq(FlowTask::getStatus, WorkflowStatuses.TASK_PENDING)
                        .set(FlowTask::getStatus, decision)
                        .set(FlowTask::getCommentText, comment)
                        .set(FlowTask::getCompletedAt, now));
        if (cas == 0) {
            throw taskNotPending();
        }
        task.setCommentText(comment);
        task.setCompletedAt(now);
        task.setStatus(decision);
        return task;
    }

    private static boolean isApproveTask(FlowTask task) {
        String kind = StringUtils.hasText(task.getTaskKind())
                ? task.getTaskKind().trim().toUpperCase()
                : WorkflowStatuses.TASK_KIND_APPROVE;
        return WorkflowStatuses.TASK_KIND_APPROVE.equals(kind);
    }

    private static BusinessException taskNotFound() {
        return new BusinessException(
                WorkflowErrorCodes.WORKFLOW_TASK_NOT_FOUND,
                "result.WORKFLOW_TASK_NOT_FOUND",
                "流程任务不存在");
    }

    private static BusinessException taskNotPending() {
        return new BusinessException(
                WorkflowErrorCodes.WORKFLOW_TASK_NOT_PENDING,
                "result.WORKFLOW_TASK_NOT_PENDING",
                "任务当前状态不可办理");
    }
}
