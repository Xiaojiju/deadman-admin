package com.mtfm.deadman.extension.workflow.spi;

/**
 * 人工任务办结后节点侧结果（由 {@link NodeHandler#onTaskCompleted} 返回）。
 */
public sealed interface TaskOutcome {

    /**
     * 同节点仍有待办，暂不释放令牌。
     */
    record WaitMore() implements TaskOutcome {
    }

    /**
     * 释放本节点 WAIT 令牌并继续推进。
     *
     * @param fromNode 释放后的推进起点（通常为任务节点编码）
     */
    record Release(String fromNode) implements TaskOutcome {
    }

    /**
     * 驳回/中止实例。
     *
     * @param reason 原因说明
     */
    record Abort(String reason) implements TaskOutcome {
    }

    /**
     * 退回至白名单内上游节点并重提（实例保持 RUNNING）。
     *
     * @param targetNode 目标节点编码
     * @param reason     原因说明
     */
    record RejectToNode(String targetNode, String reason) implements TaskOutcome {
    }
}
