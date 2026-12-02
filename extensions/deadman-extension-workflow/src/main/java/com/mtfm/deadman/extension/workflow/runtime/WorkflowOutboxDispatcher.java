package com.mtfm.deadman.extension.workflow.runtime;

import java.util.List;

import org.springframework.stereotype.Component;

import com.mtfm.deadman.extension.workflow.config.WorkflowPluginProperties;
import com.mtfm.deadman.extension.workflow.entity.FlowDefNode;
import com.mtfm.deadman.extension.workflow.entity.FlowInstance;
import com.mtfm.deadman.extension.workflow.entity.FlowOutbox;
import com.mtfm.deadman.extension.workflow.mapper.FlowInstanceMapper;
import com.mtfm.deadman.extension.workflow.service.WorkflowDefinitionService;
import com.mtfm.deadman.extension.workflow.service.WorkflowRuntimeService;
import com.mtfm.deadman.extension.workflow.spi.WorkflowServiceInvoker;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 出站调度：认领 →（事务外）HTTP → 单事务成功落库并唤醒。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WorkflowOutboxDispatcher {

    private final WorkflowOutboxService workflowOutboxService;
    private final FlowInstanceMapper flowInstanceMapper;
    private final WorkflowDefinitionService definitionService;
    private final WorkflowServiceInvoker workflowServiceInvoker;
    private final WorkflowRuntimeService workflowRuntimeService;
    private final WorkflowPluginProperties properties;

    /**
     * 处理到期出站（供定时任务与测试显式调用）。
     *
     * @return 本轮尝试条数
     */
    public int dispatchDue() {
        int batch = Math.max(1, properties.getService().getOutboxBatchSize());
        List<FlowOutbox> due = workflowOutboxService.listDue(batch);
        int handled = 0;
        for (FlowOutbox row : due) {
            try {
                processOne(row.getId());
                handled++;
            } catch (RuntimeException ex) {
                log.warn("出站处理失败: outboxId={}, msg={}", row.getId(), ex.getMessage());
            }
        }
        return handled;
    }

    /**
     * 处理单条出站。
     *
     * @param outboxId 出站 ID
     */
    public void processOne(Long outboxId) {
        FlowOutbox claimed = workflowOutboxService.claim(outboxId);
        if (claimed == null) {
            return;
        }
        FlowInstance instance = flowInstanceMapper.selectById(claimed.getInstanceId());
        if (instance == null || !WorkflowStatuses.INSTANCE_RUNNING.equals(instance.getStatus())) {
            workflowOutboxService.markFailed(claimed.getId(), "实例不存在或非 RUNNING", instance, null);
            return;
        }
        if (!workflowOutboxService.hasWaitToken(claimed)) {
            workflowOutboxService.markFailed(claimed.getId(), "令牌已作废，放弃唤醒", instance, null);
            return;
        }
        FlowDefNode node = definitionService.listNodes(instance.getDefinitionId()).stream()
                .filter(n -> claimed.getNodeCode().equals(n.getNodeCode()))
                .findFirst()
                .orElse(null);
        if (node == null) {
            workflowOutboxService.markFailed(
                    claimed.getId(), "节点不存在: " + claimed.getNodeCode(), instance, null);
            return;
        }
        try {
            String body = workflowServiceInvoker.invoke(instance, node, claimed);
            String truncated = WorkflowOutboxService.truncateResponse(body);
            workflowRuntimeService.completeOutboxAndResume(
                    claimed.getId(), instance.getId(), claimed.getNodeCode(), truncated);
        } catch (RuntimeException ex) {
            workflowOutboxService.markFailedOrRetry(claimed.getId(), ex.getMessage(), instance, node);
            throw ex;
        }
    }
}
