package com.mtfm.deadman.extension.workflow.handler;

import org.springframework.stereotype.Component;

import com.mtfm.deadman.extension.workflow.runtime.WorkflowOutboxService;
import com.mtfm.deadman.extension.workflow.spi.NodeContext;
import com.mtfm.deadman.extension.workflow.spi.NodeHandler;
import com.mtfm.deadman.extension.workflow.spi.NodeOutcome;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;

import lombok.RequiredArgsConstructor;

/**
 * 服务节点：入队出站后停靠，由调度器唤醒。
 */
@Component
@RequiredArgsConstructor
public class ServiceNodeHandler implements NodeHandler {

    private final WorkflowOutboxService workflowOutboxService;

    @Override
    public String type() {
        return WorkflowStatuses.NODE_SERVICE;
    }

    @Override
    public NodeOutcome execute(NodeContext ctx) {
        workflowOutboxService.enqueue(ctx.instance(), ctx.node(), ctx.scope(), ctx.vars());
        return new NodeOutcome.Parked(WorkflowStatuses.NODE_SERVICE);
    }
}
