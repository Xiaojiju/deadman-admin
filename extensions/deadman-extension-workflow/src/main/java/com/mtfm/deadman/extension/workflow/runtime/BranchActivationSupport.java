package com.mtfm.deadman.extension.workflow.runtime;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.entity.FlowDefNode;
import com.mtfm.deadman.extension.workflow.entity.FlowInstance;
import com.mtfm.deadman.extension.workflow.spi.ExecutionScope;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;

import lombok.RequiredArgsConstructor;

/**
 * 分叉后激活分支：APPROVE 建待办 / SERVICE 入队（令牌已由引擎 fork 为 WAIT）。
 */
@Component
@RequiredArgsConstructor
public class BranchActivationSupport {

    private final WorkflowApproveTaskFactory approveTaskFactory;
    private final WorkflowOutboxService workflowOutboxService;
    private final FlowVarService flowVarService;

    /**
     * 激活各分支节点副作用。
     *
     * @param instance 实例
     * @param targets  分支编码
     * @param nodeMap  节点表
     */
    public void activate(FlowInstance instance, List<String> targets, Map<String, FlowDefNode> nodeMap) {
        Map<String, Object> vars = flowVarService.conditionVars(instance.getId());
        for (String branchCode : targets) {
            FlowDefNode branch = nodeMap.get(branchCode);
            if (branch == null) {
                throw topology("分叉分支节点不存在: " + branchCode);
            }
            String type = branch.getNodeType();
            if (WorkflowStatuses.NODE_APPROVE.equals(type)) {
                // 并行分支暂不支持空审批人自动跳过（避免汇合令牌悬挂）
                approveTaskFactory.createApproveTasks(instance, branch, vars, false);
            } else if (WorkflowStatuses.NODE_SERVICE.equals(type)) {
                workflowOutboxService.enqueue(instance, branch, new ExecutionScope(), vars);
            } else {
                throw topology("分叉分支必须是 APPROVE 或 SERVICE: " + branchCode);
            }
        }
    }

    private static BusinessException topology(String detail) {
        return new BusinessException(
                WorkflowErrorCodes.WORKFLOW_TOPOLOGY_INVALID,
                "result.WORKFLOW_TOPOLOGY_INVALID",
                "流程拓扑异常：" + detail,
                detail);
    }
}
