package com.mtfm.deadman.extension.workflow.handler;

import org.springframework.stereotype.Component;

import com.mtfm.deadman.extension.workflow.spi.NodeContext;
import com.mtfm.deadman.extension.workflow.spi.NodeHandler;
import com.mtfm.deadman.extension.workflow.spi.NodeOutcome;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;

/**
 * 结束节点：返回 Complete，由引擎落终态与归档。
 */
@Component
public class EndNodeHandler implements NodeHandler {

    @Override
    public String type() {
        return WorkflowStatuses.NODE_END;
    }

    @Override
    public NodeOutcome execute(NodeContext ctx) {
        return new NodeOutcome.Complete();
    }
}
