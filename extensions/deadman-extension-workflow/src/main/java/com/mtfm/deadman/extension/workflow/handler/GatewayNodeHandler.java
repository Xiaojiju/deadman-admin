package com.mtfm.deadman.extension.workflow.handler;

import org.springframework.stereotype.Component;

import com.mtfm.deadman.extension.workflow.runtime.EdgeRouter;
import com.mtfm.deadman.extension.workflow.spi.NodeContext;
import com.mtfm.deadman.extension.workflow.spi.NodeHandler;
import com.mtfm.deadman.extension.workflow.spi.NodeOutcome;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;

import lombok.RequiredArgsConstructor;

/**
 * 互斥网关：条件择一路继续。
 */
@Component
@RequiredArgsConstructor
public class GatewayNodeHandler implements NodeHandler {

    private final EdgeRouter edgeRouter;

    @Override
    public String type() {
        return WorkflowStatuses.NODE_GATEWAY;
    }

    @Override
    public NodeOutcome execute(NodeContext ctx) {
        return new NodeOutcome.Continue(edgeRouter.pickExclusive(
                ctx.node().getNodeCode(), ctx.edges(), ctx.vars()));
    }
}
