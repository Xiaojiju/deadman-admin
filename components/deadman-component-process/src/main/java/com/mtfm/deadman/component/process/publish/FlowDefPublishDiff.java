package com.mtfm.deadman.component.process.publish;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.util.StringUtils;

import com.mtfm.deadman.extension.workflow.entity.FlowDefEdge;
import com.mtfm.deadman.extension.workflow.entity.FlowDefNode;
import com.mtfm.deadman.extension.workflow.entity.FlowDefinition;

/**
 * 对比两次发布的结构化图，产出语义变更列表（非文本 diff）。
 */
public final class FlowDefPublishDiff {

    private FlowDefPublishDiff() {
    }

    /**
     * 对比元信息与节点/边。
     *
     * @param previousDef   上一已发布定义（可空，表示首次发布）
     * @param previousNodes 上一版本节点
     * @param previousEdges 上一版本边
     * @param nextDef       新发布定义
     * @param nextNodes     新节点
     * @param nextEdges     新边
     * @return 变更列表
     */
    public static List<FlowDefSemanticChange> diff(
            FlowDefinition previousDef,
            List<FlowDefNode> previousNodes,
            List<FlowDefEdge> previousEdges,
            FlowDefinition nextDef,
            List<FlowDefNode> nextNodes,
            List<FlowDefEdge> nextEdges) {
        List<FlowDefSemanticChange> changes = new ArrayList<>();
        if (previousDef == null) {
            for (FlowDefNode node : nextNodes) {
                changes.add(new FlowDefSemanticChange(
                        FlowDefChangeKinds.NODE_ADDED, node.getNodeCode(), null, summarizeNode(node)));
            }
            for (FlowDefEdge edge : nextEdges) {
                changes.add(new FlowDefSemanticChange(
                        FlowDefChangeKinds.EDGE_ADDED, edgeKey(edge), null, summarizeEdge(edge)));
            }
            return changes;
        }
        if (!Objects.equals(nullToEmpty(previousDef.getTitle()), nullToEmpty(nextDef.getTitle()))) {
            changes.add(new FlowDefSemanticChange(
                    FlowDefChangeKinds.META_TITLE_CHANGED,
                    "title",
                    previousDef.getTitle(),
                    nextDef.getTitle()));
        }
        if (!Objects.equals(nullToEmpty(previousDef.getCategory()), nullToEmpty(nextDef.getCategory()))) {
            changes.add(new FlowDefSemanticChange(
                    FlowDefChangeKinds.META_CATEGORY_CHANGED,
                    "category",
                    previousDef.getCategory(),
                    nextDef.getCategory()));
        }
        if (!Objects.equals(nullToEmpty(previousDef.getUrgency()), nullToEmpty(nextDef.getUrgency()))) {
            changes.add(new FlowDefSemanticChange(
                    FlowDefChangeKinds.META_URGENCY_CHANGED,
                    "urgency",
                    previousDef.getUrgency(),
                    nextDef.getUrgency()));
        }

        Map<String, FlowDefNode> beforeNodes = indexNodes(previousNodes);
        Map<String, FlowDefNode> afterNodes = indexNodes(nextNodes);
        for (String code : afterNodes.keySet()) {
            FlowDefNode after = afterNodes.get(code);
            FlowDefNode before = beforeNodes.remove(code);
            if (before == null) {
                changes.add(new FlowDefSemanticChange(
                        FlowDefChangeKinds.NODE_ADDED, code, null, summarizeNode(after)));
                continue;
            }
            if (!Objects.equals(before.getNodeType(), after.getNodeType())) {
                changes.add(new FlowDefSemanticChange(
                        FlowDefChangeKinds.NODE_TYPE_CHANGED, code, before.getNodeType(), after.getNodeType()));
            }
            if (!Objects.equals(before.getNodeName(), after.getNodeName())) {
                changes.add(new FlowDefSemanticChange(
                        FlowDefChangeKinds.NODE_NAME_CHANGED, code, before.getNodeName(), after.getNodeName()));
            }
            String beforeAssignee = assigneeKey(before);
            String afterAssignee = assigneeKey(after);
            if (!Objects.equals(beforeAssignee, afterAssignee)) {
                changes.add(new FlowDefSemanticChange(
                        FlowDefChangeKinds.NODE_ASSIGNEE_CHANGED, code, beforeAssignee, afterAssignee));
            }
            if (!Objects.equals(
                    nullToEmpty(before.getApproveMode()), nullToEmpty(after.getApproveMode()))) {
                changes.add(new FlowDefSemanticChange(
                        FlowDefChangeKinds.NODE_APPROVE_MODE_CHANGED,
                        code,
                        before.getApproveMode(),
                        after.getApproveMode()));
            }
            if (!Objects.equals(before.getSlaHours(), after.getSlaHours())) {
                changes.add(new FlowDefSemanticChange(
                        FlowDefChangeKinds.NODE_SLA_CHANGED,
                        code,
                        str(before.getSlaHours()),
                        str(after.getSlaHours())));
            }
            if (!Objects.equals(nullToEmpty(before.getConfigJson()), nullToEmpty(after.getConfigJson()))) {
                changes.add(new FlowDefSemanticChange(
                        FlowDefChangeKinds.NODE_CONFIG_CHANGED,
                        code,
                        before.getConfigJson(),
                        after.getConfigJson()));
            }
        }
        for (FlowDefNode removed : beforeNodes.values()) {
            changes.add(new FlowDefSemanticChange(
                    FlowDefChangeKinds.NODE_REMOVED,
                    removed.getNodeCode(),
                    summarizeNode(removed),
                    null));
        }

        Map<String, FlowDefEdge> beforeEdges = indexEdges(previousEdges);
        Map<String, FlowDefEdge> afterEdges = indexEdges(nextEdges);
        for (String key : afterEdges.keySet()) {
            FlowDefEdge after = afterEdges.get(key);
            FlowDefEdge before = beforeEdges.remove(key);
            if (before == null) {
                changes.add(new FlowDefSemanticChange(
                        FlowDefChangeKinds.EDGE_ADDED, key, null, summarizeEdge(after)));
                continue;
            }
            if (!Objects.equals(
                    nullToEmpty(before.getConditionExpr()), nullToEmpty(after.getConditionExpr()))) {
                changes.add(new FlowDefSemanticChange(
                        FlowDefChangeKinds.EDGE_CONDITION_CHANGED,
                        key,
                        before.getConditionExpr(),
                        after.getConditionExpr()));
            }
            Integer beforeDefault = before.getIsDefault() == null ? 0 : before.getIsDefault();
            Integer afterDefault = after.getIsDefault() == null ? 0 : after.getIsDefault();
            if (!Objects.equals(beforeDefault, afterDefault)) {
                changes.add(new FlowDefSemanticChange(
                        FlowDefChangeKinds.EDGE_DEFAULT_CHANGED,
                        key,
                        str(beforeDefault),
                        str(afterDefault)));
            }
        }
        for (FlowDefEdge removed : beforeEdges.values()) {
            changes.add(new FlowDefSemanticChange(
                    FlowDefChangeKinds.EDGE_REMOVED, edgeKey(removed), summarizeEdge(removed), null));
        }
        return changes;
    }

    private static Map<String, FlowDefNode> indexNodes(List<FlowDefNode> nodes) {
        Map<String, FlowDefNode> map = new LinkedHashMap<>();
        if (nodes == null) {
            return map;
        }
        for (FlowDefNode node : nodes) {
            map.put(node.getNodeCode(), node);
        }
        return map;
    }

    private static Map<String, FlowDefEdge> indexEdges(List<FlowDefEdge> edges) {
        Map<String, FlowDefEdge> map = new LinkedHashMap<>();
        if (edges == null) {
            return map;
        }
        for (FlowDefEdge edge : edges) {
            map.put(edgeKey(edge), edge);
        }
        return map;
    }

    private static String edgeKey(FlowDefEdge edge) {
        return edge.getFromNode() + "->" + edge.getToNode();
    }

    private static String summarizeNode(FlowDefNode node) {
        return node.getNodeType()
                + "|"
                + node.getNodeName()
                + "|"
                + assigneeKey(node)
                + "|"
                + nullToEmpty(node.getApproveMode())
                + "|"
                + nullToEmpty(node.getConfigJson());
    }

    private static String summarizeEdge(FlowDefEdge edge) {
        return nullToEmpty(edge.getConditionExpr())
                + "|default="
                + (edge.getIsDefault() != null && edge.getIsDefault() == 1);
    }

    private static String assigneeKey(FlowDefNode node) {
        return nullToEmpty(node.getAssigneeType()) + ":" + nullToEmpty(node.getAssigneeRef());
    }

    private static String nullToEmpty(String value) {
        return StringUtils.hasText(value) ? value : "";
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
