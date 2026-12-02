package com.mtfm.deadman.extension.workflow.handler;

import org.springframework.stereotype.Component;

import com.mtfm.deadman.extension.workflow.runtime.EdgeRouter;
import com.mtfm.deadman.extension.workflow.spi.NodeContext;
import com.mtfm.deadman.extension.workflow.spi.NodeHandler;
import com.mtfm.deadman.extension.workflow.spi.NodeOutcome;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;

import lombok.RequiredArgsConstructor;

/**
 * 包含网关：返回命中的多目标（或默认边），由引擎 fork 并激活。
 */
@Component
@RequiredArgsConstructor
public class InclusiveNodeHandler implements NodeHandler {

    private final EdgeRouter edgeRouter;

    @Override
    public String type() {
        return WorkflowStatuses.NODE_INCLUSIVE;
    }

    @Override
    public NodeOutcome execute(NodeContext ctx) {
        return new NodeOutcome.Continue(edgeRouter.pickInclusive(
                ctx.node().getNodeCode(), ctx.edges(), ctx.vars()));
    }
}
