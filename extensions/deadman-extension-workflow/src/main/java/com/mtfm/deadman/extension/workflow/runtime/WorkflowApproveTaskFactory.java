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
 * <p>MANAGER 解析为空时写入 SKIPPED 痕迹任务并返回 {@code false}，由调用方决定是否继续推进。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WorkflowApproveTaskFactory {

    private final AssigneeResolverRegistry assigneeResolverRegistry;
    private final FlowTaskMapper flowTaskMapper;
    private final WorkflowEventPublisher eventPublisher;

    /**
     * 按节点办理策略创建审批待办并触发任务创建事件（允许 MANAGER 空结果跳过）。
     *
     * @param instance 实例
     * @param node     APPROVE 节点
     * @param vars     变量（审批人解析可读）
     * @return true 已创建待办；false 无审批人已跳过
     */
    public boolean createApproveTasks(FlowInstance instance, FlowDefNode node, Map<String, Object> vars) {
        return createApproveTasks(instance, node, vars, true);
    }

    /**
     * 按节点办理策略创建审批待办。
     *
     * @param instance      实例
     * @param node          APPROVE 节点
     * @param vars          变量
     * @param autoSkipEmpty true 时 MANAGER 空结果写入 SKIPPED 并返回 false；false 时抛业务异常
     * @return true 已创建待办；false 无审批人已跳过
     */
    public boolean createApproveTasks(
            FlowInstance instance, FlowDefNode node, Map<String, Object> vars, boolean autoSkipEmpty) {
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
        if (assignees.isEmpty()) {
            if (!autoSkipEmpty) {
                throw new com.mtfm.deadman.common.exception.BusinessException(
                        com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes
                                .WORKFLOW_ASSIGNEE_RESOLVE_FAILED,
                        "result.WORKFLOW_ASSIGNEE_RESOLVE_FAILED",
                        "无法解析审批人：结果为空",
                        "结果为空");
            }
            insertSkippedTask(instance, node);
            log.info(
                    "审批节点自动跳过：无审批人 instanceId={}, node={}, assigneeType={}",
                    instance.getId(),
                    node.getNodeCode(),
                    node.getAssigneeType());
            return false;
        }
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
        return true;
    }

    /**
     * 写入跳过痕迹，便于时间线展示「无部门主管自动跳过」。
     */
    private void insertSkippedTask(FlowInstance instance, FlowDefNode node) {
        FlowTask skipped = FlowTask.builder()
                .instanceId(instance.getId())
                .nodeCode(node.getNodeCode())
                .nodeName(node.getNodeName())
                .assigneeUserId(instance.getStarterUserId())
                .taskKind(WorkflowStatuses.TASK_KIND_APPROVE)
                .status(WorkflowStatuses.TASK_SKIPPED)
                .commentText("无部门主管，自动跳过")
                .build();
        flowTaskMapper.insert(skipped);
        eventPublisher.taskCreated(instance, skipped);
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
