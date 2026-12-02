package com.mtfm.deadman.extension.workflow.handler;

import org.springframework.stereotype.Component;

import com.mtfm.deadman.extension.workflow.runtime.EdgeRouter;
import com.mtfm.deadman.extension.workflow.spi.NodeContext;
import com.mtfm.deadman.extension.workflow.spi.NodeHandler;
import com.mtfm.deadman.extension.workflow.spi.NodeOutcome;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;

import lombok.RequiredArgsConstructor;

/**
 * 汇合节点：进入后沿唯一出边继续。
 */
@Component
@RequiredArgsConstructor
public class JoinNodeHandler implements NodeHandler {

    private final EdgeRouter edgeRouter;

    @Override
    public String type() {
        return WorkflowStatuses.NODE_JOIN;
    }

    @Override
    public NodeOutcome execute(NodeContext ctx) {
        return new NodeOutcome.Continue(edgeRouter.requireSingle(ctx.node().getNodeCode(), ctx.edges()));
    }
}
