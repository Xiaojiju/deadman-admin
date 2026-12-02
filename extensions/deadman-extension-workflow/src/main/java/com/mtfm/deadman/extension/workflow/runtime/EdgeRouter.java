package com.mtfm.deadman.extension.workflow.runtime;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.entity.FlowDefEdge;
import com.mtfm.deadman.extension.workflow.entity.FlowDefNode;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;

import lombok.RequiredArgsConstructor;

/**
 * 出边路由唯一实现：条件求值、默认边、全出边与汇合解析。
 */
@Component
@RequiredArgsConstructor
public class EdgeRouter {

    private final GatewayConditionEvaluator gatewayConditionEvaluator;

    /**
     * 恰好一条出边（离开 APPROVE/SERVICE/JOIN/START 等）。
     *
     * @param fromNode 起点
     * @param edges    边集
     * @return 单元素目标列表
     */
    public List<String> requireSingle(String fromNode, List<FlowDefEdge> edges) {
        List<String> outs = allOutgoing(fromNode, edges);
        if (outs.size() != 1) {
            throw topology("节点出度必须为 1: " + fromNode);
        }
        return outs;
    }

    /**
     * 全部出边目标（PARALLEL）。
     *
     * @param fromNode 起点
     * @param edges    边集
     * @return 目标列表
     */
    public List<String> allOutgoing(String fromNode, List<FlowDefEdge> edges) {
        return outgoingEdges(fromNode, edges).stream().map(FlowDefEdge::getToNode).toList();
    }

    /**
     * 互斥网关：条件命中一条，否则默认边。
     *
     * @param fromNode 网关编码
     * @param edges    边集
     * @param vars     条件变量
     * @return 单目标
     */
    public List<String> pickExclusive(String fromNode, List<FlowDefEdge> edges, Map<String, Object> vars) {
        List<FlowDefEdge> outs = outgoingEdges(fromNode, edges);
        if (outs.size() < 2) {
            throw topology("GATEWAY 至少需要 2 条出边: " + fromNode);
        }
        for (FlowDefEdge edge : outs) {
            if (edge.getIsDefault() != null && edge.getIsDefault() == 1) {
                continue;
            }
            if (StringUtils.hasText(edge.getConditionExpr())
                    && gatewayConditionEvaluator.matches(edge.getConditionExpr(), vars)) {
                return List.of(edge.getToNode());
            }
        }
        return outs.stream()
                .filter(e -> e.getIsDefault() != null && e.getIsDefault() == 1)
                .map(FlowDefEdge::getToNode)
                .findFirst()
                .map(List::of)
                .orElseThrow(() -> topology("GATEWAY 缺少默认边: " + fromNode));
    }

    /**
     * 包含网关：命中的条件边全部激活；皆未命中则默认边。
     *
     * @param fromNode 网关编码
     * @param edges    边集
     * @param vars     条件变量
     * @return 一或多目标
     */
    public List<String> pickInclusive(String fromNode, List<FlowDefEdge> edges, Map<String, Object> vars) {
        List<FlowDefEdge> outs = outgoingEdges(fromNode, edges);
        if (outs.size() < 2) {
            throw topology("INCLUSIVE 至少需要 2 条出边: " + fromNode);
        }
        List<String> matched = new ArrayList<>();
        String defaultTarget = null;
        for (FlowDefEdge edge : outs) {
            if (edge.getIsDefault() != null && edge.getIsDefault() == 1) {
                defaultTarget = edge.getToNode();
                continue;
            }
            if (StringUtils.hasText(edge.getConditionExpr())
                    && gatewayConditionEvaluator.matches(edge.getConditionExpr(), vars)) {
                matched.add(edge.getToNode());
            }
        }
        if (!matched.isEmpty()) {
            return List.copyOf(matched);
        }
        if (defaultTarget == null) {
            throw topology("INCLUSIVE 缺少默认边: " + fromNode);
        }
        return List.of(defaultTarget);
    }

    /**
     * 分叉分支必须汇合到同一 JOIN。
     *
     * @param branchCodes 分支节点
     * @param edges       边集
     * @param nodeMap     节点表
     * @return JOIN 编码
     */
    public String requireJoinOfBranches(
            List<String> branchCodes, List<FlowDefEdge> edges, Map<String, FlowDefNode> nodeMap) {
        String join = null;
        for (String branch : branchCodes) {
            List<String> nexts = allOutgoing(branch, edges);
            if (nexts.size() != 1) {
                throw topology("分叉分支缺少唯一后继: " + branch);
            }
            String candidate = nexts.getFirst();
            FlowDefNode node = nodeMap.get(candidate);
            if (node == null || !WorkflowStatuses.NODE_JOIN.equals(node.getNodeType())) {
                throw topology("分叉分支未汇合到 JOIN: " + branch);
            }
            if (join == null) {
                join = candidate;
            } else if (!join.equals(candidate)) {
                throw topology("分叉分支汇合点不一致");
            }
        }
        if (join == null) {
            throw topology("分叉缺少 JOIN");
        }
        return join;
    }

    private static List<FlowDefEdge> outgoingEdges(String fromNode, List<FlowDefEdge> edges) {
        return edges.stream()
                .filter(e -> fromNode.equals(e.getFromNode()))
                .sorted(Comparator.comparing(e -> e.getSortOrder() == null ? 0 : e.getSortOrder()))
                .toList();
    }

    private static BusinessException topology(String detail) {
        return new BusinessException(
                WorkflowErrorCodes.WORKFLOW_TOPOLOGY_INVALID,
                "result.WORKFLOW_TOPOLOGY_INVALID",
                "流程拓扑异常：" + detail,
                detail);
    }
}
