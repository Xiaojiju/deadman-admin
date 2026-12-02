package com.mtfm.deadman.extension.workflow.runtime;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.mtfm.deadman.extension.workflow.entity.FlowDefNode;
import com.mtfm.deadman.extension.workflow.entity.FlowInstance;
import com.mtfm.deadman.extension.workflow.entity.FlowTask;
import com.mtfm.deadman.extension.workflow.mapper.FlowTaskMapper;
import com.mtfm.deadman.extension.workflow.spi.AssigneeResolveContext;
import com.mtfm.deadman.extension.workflow.spi.AssigneeResolverRegistry;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 审批待办创建：供 APPROVE / PARALLEL / INCLUSIVE 等处理器复用。
 * <p>SINGLE：仅取解析结果第一人；ALL/ANY：去重后全员各一条。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WorkflowApproveTaskFactory {

    private final AssigneeResolverRegistry assigneeResolverRegistry;
    private final FlowTaskMapper flowTaskMapper;
    private final WorkflowEventPublisher eventPublisher;

    /**
     * 按节点办理策略创建审批待办并触发任务创建事件。
     *
     * @param instance 实例
     * @param node     APPROVE 节点
     * @param vars     变量（审批人解析可读）
     */
    public void createApproveTasks(FlowInstance instance, FlowDefNode node, Map<String, Object> vars) {
        Map<String, Object> safeVars = vars == null ? Collections.emptyMap() : vars;
        List<Long> assignees = assigneeResolverRegistry.resolve(
                node.getAssigneeType(),
                node.getAssigneeRef(),
                new AssigneeResolveContext(
                        instance.getStarterUserId(),
                        instance.getDefKey(),
                        node.getNodeCode(),
                        instance.getFormJson(),
                        safeVars));
        String mode = resolveApproveMode(node);
        if (WorkflowStatuses.APPROVE_MODE_SINGLE.equals(mode) && assignees.size() > 1) {
            throw new com.mtfm.deadman.common.exception.BusinessException(
                    com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes.WORKFLOW_DSL_INVALID,
                    "result.WORKFLOW_DSL_INVALID",
                    "流程 DSL 校验失败：SINGLE 办理策略解析出多名审批人: " + node.getNodeCode(),
                    "SINGLE 办理策略解析出多名审批人: " + node.getNodeCode());
        }
        List<Long> targets = WorkflowStatuses.APPROVE_MODE_SINGLE.equals(mode)
                ? List.of(assignees.getFirst())
                : assignees.stream().distinct().toList();
        LocalDateTime due = null;
        if (node.getSlaHours() != null && node.getSlaHours() > 0) {
            due = LocalDateTime.now().plusHours(node.getSlaHours());
        }
        for (Long assignee : targets) {
            FlowTask task = FlowTask.builder()
                    .instanceId(instance.getId())
                    .nodeCode(node.getNodeCode())
                    .nodeName(node.getNodeName())
                    .assigneeUserId(assignee)
                    .taskKind(WorkflowStatuses.TASK_KIND_APPROVE)
                    .status(WorkflowStatuses.TASK_PENDING)
                    .dueTime(due)
                    .build();
            flowTaskMapper.insert(task);
            eventPublisher.taskCreated(instance, task);
        }
    }

    /**
     * 解析办理策略；空则 SINGLE。
     *
     * @param node 节点
     * @return 策略
     */
    public static String resolveApproveMode(FlowDefNode node) {
        if (node == null || !StringUtils.hasText(node.getApproveMode())) {
            return WorkflowStatuses.APPROVE_MODE_SINGLE;
        }
        return node.getApproveMode().trim().toUpperCase();
    }
}
