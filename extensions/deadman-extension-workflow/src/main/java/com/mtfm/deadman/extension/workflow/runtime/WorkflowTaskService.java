package com.mtfm.deadman.extension.workflow.runtime;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mtfm.deadman.extension.workflow.entity.FlowTask;
import com.mtfm.deadman.extension.workflow.mapper.FlowTaskMapper;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;

import lombok.RequiredArgsConstructor;

/**
 * 任务域读写：待办计数、取消与抄送清理（供 handler / 出站审计复用）。
 */
@Service
@RequiredArgsConstructor
public class WorkflowTaskService {

    private final FlowTaskMapper flowTaskMapper;

    /**
     * 同节点仍 PENDING 的审批任务数。
     *
     * @param instanceId 实例
     * @param nodeCode   节点
     * @return 数量
     */
    public long countPendingApprove(Long instanceId, String nodeCode) {
        return flowTaskMapper.selectCount(new LambdaQueryWrapper<FlowTask>()
                .eq(FlowTask::getInstanceId, instanceId)
                .eq(FlowTask::getNodeCode, nodeCode)
                .and(w -> w.eq(FlowTask::getTaskKind, WorkflowStatuses.TASK_KIND_APPROVE)
                        .or()
                        .isNull(FlowTask::getTaskKind)
                        .or()
                        .eq(FlowTask::getTaskKind, ""))
                .eq(FlowTask::getStatus, WorkflowStatuses.TASK_PENDING));
    }

    /**
     * 取消同节点其余审批待办（或签推进）。
     *
     * @param instanceId    实例
     * @param nodeCode      节点
     * @param excludeTaskId 保留的任务
     */
    public void cancelPendingApproveOnNode(Long instanceId, String nodeCode, Long excludeTaskId) {
        List<FlowTask> pending = flowTaskMapper.selectList(new LambdaQueryWrapper<FlowTask>()
                .eq(FlowTask::getInstanceId, instanceId)
                .eq(FlowTask::getNodeCode, nodeCode)
                .and(w -> w.eq(FlowTask::getTaskKind, WorkflowStatuses.TASK_KIND_APPROVE)
                        .or()
                        .isNull(FlowTask::getTaskKind)
                        .or()
                        .eq(FlowTask::getTaskKind, ""))
                .eq(FlowTask::getStatus, WorkflowStatuses.TASK_PENDING));
        LocalDateTime now = LocalDateTime.now();
        for (FlowTask row : pending) {
            if (Objects.equals(row.getId(), excludeTaskId)) {
                continue;
            }
            row.setStatus(WorkflowStatuses.TASK_CANCELLED);
            row.setCompletedAt(now);
            flowTaskMapper.updateById(row);
        }
    }

    /**
     * 取消实例上全部 PENDING 待办。
     *
     * @param instanceId    实例
     * @param excludeTaskId 保留的任务（可空）
     */
    public void cancelAllPending(Long instanceId, Long excludeTaskId) {
        List<FlowTask> pending = flowTaskMapper.selectList(new LambdaQueryWrapper<FlowTask>()
                .eq(FlowTask::getInstanceId, instanceId)
                .eq(FlowTask::getStatus, WorkflowStatuses.TASK_PENDING));
        LocalDateTime now = LocalDateTime.now();
        for (FlowTask row : pending) {
            if (Objects.equals(row.getId(), excludeTaskId)) {
                continue;
            }
            row.setStatus(WorkflowStatuses.TASK_CANCELLED);
            row.setCompletedAt(now);
            flowTaskMapper.updateById(row);
        }
    }

    /**
     * 实例终止或退回时清理未阅抄送。
     *
     * @param instanceId 实例
     */
    public void cancelUnreadCc(Long instanceId) {
        List<FlowTask> unread = flowTaskMapper.selectList(new LambdaQueryWrapper<FlowTask>()
                .eq(FlowTask::getInstanceId, instanceId)
                .eq(FlowTask::getTaskKind, WorkflowStatuses.TASK_KIND_CC)
                .eq(FlowTask::getStatus, WorkflowStatuses.TASK_CC_UNREAD));
        LocalDateTime now = LocalDateTime.now();
        for (FlowTask row : unread) {
            row.setStatus(WorkflowStatuses.TASK_CC_CANCELLED);
            row.setCompletedAt(now);
            flowTaskMapper.updateById(row);
        }
    }

    /**
     * 写入系统审计任务（如出站跳过）。
     *
     * @param task 任务实体
     */
    public void insert(FlowTask task) {
        flowTaskMapper.insert(task);
    }
}
