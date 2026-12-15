package com.mtfm.deadman.extension.workflow.handler;

import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.entity.FlowTask;
import com.mtfm.deadman.extension.workflow.runtime.ApproveRejectConfigParser;
import com.mtfm.deadman.extension.workflow.runtime.EdgeRouter;
import com.mtfm.deadman.extension.workflow.runtime.WorkflowApproveTaskFactory;
import com.mtfm.deadman.extension.workflow.runtime.WorkflowTaskService;
import com.mtfm.deadman.extension.workflow.spi.NodeContext;
import com.mtfm.deadman.extension.workflow.spi.NodeHandler;
import com.mtfm.deadman.extension.workflow.spi.NodeOutcome;
import com.mtfm.deadman.extension.workflow.spi.TaskOutcome;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;

import lombok.RequiredArgsConstructor;

/**
 * 审批节点：创建待办并停靠；办结策略（或签/会签/驳回/退回）在本处理器内。
 * <p>部门主管等解析结果为空时自动跳过，沿唯一出边继续推进。
 */
@Component
@RequiredArgsConstructor
public class ApproveNodeHandler implements NodeHandler {

    private final WorkflowApproveTaskFactory approveTaskFactory;
    private final WorkflowTaskService workflowTaskService;
    private final ApproveRejectConfigParser rejectConfigParser;
    private final EdgeRouter edgeRouter;

    @Override
    public String type() {
        return WorkflowStatuses.NODE_APPROVE;
    }

    /**
     * 创建审批待办；无审批人（如未配置部门主管）时跳过并继续。
     *
     * @param ctx 节点上下文
     * @return 停靠或继续
     */
    @Override
    public NodeOutcome execute(NodeContext ctx) {
        boolean created = approveTaskFactory.createApproveTasks(ctx.instance(), ctx.node(), ctx.vars());
        if (!created) {
            return new NodeOutcome.Continue(
                    edgeRouter.requireSingle(ctx.node().getNodeCode(), ctx.edges()));
        }
        return new NodeOutcome.Parked(WorkflowStatuses.NODE_APPROVE);
    }

    /**
     * 审批办结：或签取消同节点其余待办；会签需全部通过；驳回可退回白名单节点。
     *
     * @param ctx  节点上下文
     * @param task 已办结任务
     * @return 办结结果
     */
    @Override
    public TaskOutcome onTaskCompleted(NodeContext ctx, FlowTask task) {
        String decision = task.getStatus();
        if (!WorkflowStatuses.DECISION_APPROVED.equals(decision)
                && !WorkflowStatuses.DECISION_REJECTED.equals(decision)) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_DECISION_INVALID,
                    "result.WORKFLOW_DECISION_INVALID",
                    "审批决策无效，仅支持 APPROVED 或 REJECTED");
        }
        if (WorkflowStatuses.DECISION_REJECTED.equals(decision)) {
            workflowTaskService.cancelAllPending(task.getInstanceId(), task.getId());
            if (StringUtils.hasText(ctx.rejectToNode())) {
                String target = ctx.rejectToNode().trim();
                List<String> whitelist = rejectConfigParser.parseRejectTargets(
                        ctx.node().getConfigJson(), ctx.node().getNodeCode(), false);
                if (!whitelist.contains(target)) {
                    throw new BusinessException(
                            WorkflowErrorCodes.WORKFLOW_REJECT_TARGET_INVALID,
                            "result.WORKFLOW_REJECT_TARGET_INVALID",
                            "退回目标无效：不在白名单 " + target,
                            target);
                }
                if (!ctx.nodeMap().containsKey(target)) {
                    throw new BusinessException(
                            WorkflowErrorCodes.WORKFLOW_REJECT_TARGET_INVALID,
                            "result.WORKFLOW_REJECT_TARGET_INVALID",
                            "退回目标无效：节点不存在 " + target,
                            target);
                }
                // 退回重提：保留未阅抄送痕迹，不置 CC_CANCELLED
                return new TaskOutcome.RejectToNode(target, "REJECT_TO_NODE");
            }
            workflowTaskService.cancelUnreadCc(task.getInstanceId());
            return new TaskOutcome.Abort("REJECTED");
        }
        String approveMode = WorkflowApproveTaskFactory.resolveApproveMode(ctx.node());
        if (WorkflowStatuses.APPROVE_MODE_ANY.equals(approveMode)) {
            workflowTaskService.cancelPendingApproveOnNode(
                    task.getInstanceId(), task.getNodeCode(), task.getId());
            return new TaskOutcome.Release(task.getNodeCode());
        }
        long pendingSameNode =
                workflowTaskService.countPendingApprove(task.getInstanceId(), task.getNodeCode());
        if (pendingSameNode > 0) {
            return new TaskOutcome.WaitMore();
        }
        return new TaskOutcome.Release(task.getNodeCode());
    }
}
