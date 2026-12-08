package com.mtfm.deadman.extension.workflow.handler;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mtfm.deadman.extension.workflow.entity.FlowInstance;
import com.mtfm.deadman.extension.workflow.entity.FlowTask;
import com.mtfm.deadman.extension.workflow.mapper.FlowTaskMapper;
import com.mtfm.deadman.extension.workflow.runtime.EdgeRouter;
import com.mtfm.deadman.extension.workflow.runtime.WorkflowEventPublisher;
import com.mtfm.deadman.extension.workflow.spi.AssigneeResolveContext;
import com.mtfm.deadman.extension.workflow.spi.AssigneeResolverRegistry;
import com.mtfm.deadman.extension.workflow.spi.NodeContext;
import com.mtfm.deadman.extension.workflow.spi.NodeHandler;
import com.mtfm.deadman.extension.workflow.spi.NodeOutcome;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;

import lombok.RequiredArgsConstructor;

/**
 * 抄送节点：解析抄送人并写入 CC_UNREAD 任务后，立即沿唯一出边继续，不阻塞流程。
 */
@Component
@RequiredArgsConstructor
public class CcNodeHandler implements NodeHandler {

    private final AssigneeResolverRegistry assigneeResolverRegistry;
    private final FlowTaskMapper flowTaskMapper;
    private final WorkflowEventPublisher eventPublisher;
    private final EdgeRouter edgeRouter;

    @Override
    public String type() {
        return WorkflowStatuses.NODE_CC;
    }

    @Override
    public NodeOutcome execute(NodeContext ctx) {
        FlowInstance instance = ctx.instance();
        Map<String, Object> vars = ctx.vars() == null ? Collections.emptyMap() : ctx.vars();
        String assigneeType = StringUtils.hasText(ctx.node().getAssigneeType())
                ? ctx.node().getAssigneeType().trim()
                : WorkflowStatuses.ASSIGNEE_USER;
        List<Long> targets = assigneeResolverRegistry.resolve(
                assigneeType,
                ctx.node().getAssigneeRef(),
                new AssigneeResolveContext(
                        instance.getStarterUserId(),
                        instance.getDefKey(),
                        ctx.node().getNodeCode(),
                        instance.getFormJson(),
                        vars));
        for (Long targetUserId : targets.stream().distinct().toList()) {
            if (targetUserId == null) {
                continue;
            }
            long exists = flowTaskMapper.selectCount(new LambdaQueryWrapper<FlowTask>()
                    .eq(FlowTask::getInstanceId, instance.getId())
                    .eq(FlowTask::getNodeCode, ctx.node().getNodeCode())
                    .eq(FlowTask::getAssigneeUserId, targetUserId)
                    .eq(FlowTask::getTaskKind, WorkflowStatuses.TASK_KIND_CC));
            if (exists > 0) {
                continue;
            }
            FlowTask cc = FlowTask.builder()
                    .instanceId(instance.getId())
                    .nodeCode(ctx.node().getNodeCode())
                    .nodeName(ctx.node().getNodeName())
                    .assigneeUserId(targetUserId)
                    .taskKind(WorkflowStatuses.TASK_KIND_CC)
                    .status(WorkflowStatuses.TASK_CC_UNREAD)
                    .build();
            flowTaskMapper.insert(cc);
            eventPublisher.taskCreated(instance, cc);
        }
        return new NodeOutcome.Continue(
                edgeRouter.requireSingle(ctx.node().getNodeCode(), ctx.edges()));
    }
}
