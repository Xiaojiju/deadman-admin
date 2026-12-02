package com.mtfm.deadman.extension.workflow.spi;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import com.mtfm.deadman.extension.workflow.entity.FlowDefEdge;
import com.mtfm.deadman.extension.workflow.entity.FlowDefNode;
import com.mtfm.deadman.extension.workflow.entity.FlowInstance;

/**
 * 节点执行上下文。
 *
 * @param instance     当前实例（currentNodeCode 已指向本节点）
 * @param node         当前节点定义
 * @param nodeMap      定义内全部节点
 * @param edges        定义内全部边
 * @param now          推进时刻
 * @param scope        执行令牌作用域
 * @param vars         条件/载荷可读变量（表单 + INSTANCE + 上游输出，变量优先）
 * @param rejectToNode 退回目标（办结时可选）
 */
public record NodeContext(
        FlowInstance instance,
        FlowDefNode node,
        Map<String, FlowDefNode> nodeMap,
        List<FlowDefEdge> edges,
        LocalDateTime now,
        ExecutionScope scope,
        Map<String, Object> vars,
        String rejectToNode) {

    /**
     * 无退回目标的执行上下文。
     */
    public NodeContext(
            FlowInstance instance,
            FlowDefNode node,
            Map<String, FlowDefNode> nodeMap,
            List<FlowDefEdge> edges,
            LocalDateTime now,
            ExecutionScope scope,
            Map<String, Object> vars) {
        this(instance, node, nodeMap, edges, now, scope, vars, null);
    }
}
