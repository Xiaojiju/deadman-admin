package com.mtfm.deadman.extension.workflow.handler;

import org.springframework.stereotype.Component;

import com.mtfm.deadman.extension.workflow.runtime.EdgeRouter;
import com.mtfm.deadman.extension.workflow.spi.NodeContext;
import com.mtfm.deadman.extension.workflow.spi.NodeHandler;
import com.mtfm.deadman.extension.workflow.spi.NodeOutcome;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;

import lombok.RequiredArgsConstructor;

/**
 * 并行分叉：返回全部出边目标，由引擎 fork 并激活分支。
 */
@Component
@RequiredArgsConstructor
public class ParallelNodeHandler implements NodeHandler {

    private final EdgeRouter edgeRouter;

    @Override
    public String type() {
        return WorkflowStatuses.NODE_PARALLEL;
    }

    @Override
    public NodeOutcome execute(NodeContext ctx) {
        return new NodeOutcome.Continue(edgeRouter.allOutgoing(ctx.node().getNodeCode(), ctx.edges()));
    }
}
