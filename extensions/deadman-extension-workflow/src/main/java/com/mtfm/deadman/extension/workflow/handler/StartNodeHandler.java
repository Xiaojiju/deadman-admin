package com.mtfm.deadman.extension.workflow.handler;

import org.springframework.stereotype.Component;

import com.mtfm.deadman.extension.workflow.runtime.EdgeRouter;
import com.mtfm.deadman.extension.workflow.spi.NodeContext;
import com.mtfm.deadman.extension.workflow.spi.NodeHandler;
import com.mtfm.deadman.extension.workflow.spi.NodeOutcome;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;

import lombok.RequiredArgsConstructor;

/**
 * 开始节点：沿唯一出边继续（正常由引擎离开 START，本 handler 作兜底）。
 */
@Component
@RequiredArgsConstructor
public class StartNodeHandler implements NodeHandler {

    private final EdgeRouter edgeRouter;

    @Override
    public String type() {
        return WorkflowStatuses.NODE_START;
    }

    @Override
    public NodeOutcome execute(NodeContext ctx) {
        return new NodeOutcome.Continue(edgeRouter.requireSingle(ctx.node().getNodeCode(), ctx.edges()));
    }
}
