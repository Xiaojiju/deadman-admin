package com.mtfm.deadman.extension.workflow.dsl;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.entity.FlowDefEdge;
import com.mtfm.deadman.extension.workflow.entity.FlowDefNode;
import com.mtfm.deadman.extension.workflow.entity.FlowDefinition;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;

import lombok.RequiredArgsConstructor;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * DSL 与结构化 node/edge 双向转换；兼容逻辑仅收敛于此。
 */
@Component
@RequiredArgsConstructor
public class WorkflowDslConverter {

    private final WorkflowDslValidator validator;
    private final WorkflowDslCompat dslCompat;
    private final JsonMapper jsonMapper;

    /**
     * 校验并将 DSL 转为结构化节点与边（不含持久化）。
     *
     * @param dsl          画布 DSL
     * @param definitionId 所属定义 ID
     * @return 转换结果
     */
    public ConvertedGraph toStructured(WorkflowDsl dsl, Long definitionId) {
        validator.validate(dsl);
        List<FlowDefNode> nodes = new ArrayList<>();
        int order = 0;
        for (WorkflowDsl.WorkflowDslNode n : dsl.nodes()) {
            String type = n.type().trim().toUpperCase(Locale.ROOT);
            nodes.add(FlowDefNode.builder()
                    .definitionId(definitionId)
                    .nodeCode(n.code())
                    .nodeType(type)
                    .nodeName(n.name())
                    .sortOrder(order++)
                    .assigneeType(n.assigneeType() == null ? null : n.assigneeType().trim().toUpperCase(Locale.ROOT))
                    .assigneeRef(normalizeAssigneeRef(n.assigneeType(), n.assigneeRef()))
                    .slaHours(n.slaHours())
                    .approveMode(WorkflowStatuses.NODE_APPROVE.equals(type)
                            ? normalizeApproveMode(n.approveMode())
                            : WorkflowStatuses.APPROVE_MODE_SINGLE)
                    .configJson(normalizeConfigJson(n.config()))
                    .build());
        }
        List<FlowDefEdge> edges = new ArrayList<>();
        int edgeOrder = 0;
        for (WorkflowDsl.WorkflowDslEdge e : dsl.edges()) {
            edges.add(FlowDefEdge.builder()
                    .definitionId(definitionId)
                    .fromNode(e.from())
                    .toNode(e.to())
                    .sortOrder(edgeOrder++)
                    .conditionExpr(StringUtils.hasText(e.conditionExpr()) ? e.conditionExpr().trim() : null)
                    .isDefault(Boolean.TRUE.equals(e.defaultEdge()) ? 1 : 0)
                    .build());
        }
        return new ConvertedGraph(nodes, edges);
    }

    /**
     * 结构化模型转回 DSL（画布回显）。
     *
     * @param definition 定义主表
     * @param nodes      节点
     * @param edges      边
     * @return DSL
     */
    public WorkflowDsl toDsl(FlowDefinition definition, List<FlowDefNode> nodes, List<FlowDefEdge> edges) {
        List<FlowDefNode> sortedNodes = nodes.stream()
                .sorted(Comparator.comparing(n -> n.getSortOrder() == null ? 0 : n.getSortOrder()))
                .toList();
        List<FlowDefEdge> sortedEdges = edges.stream()
                .sorted(Comparator.comparing(e -> e.getSortOrder() == null ? 0 : e.getSortOrder()))
                .toList();
        String startScopeType = null;
        String startScopeRefs = null;
        // 结构化回显时从 dslJson 补齐发起范围（节点表不存该字段）
        if (StringUtils.hasText(definition.getDslJson())) {
            try {
                WorkflowDsl.WorkflowDslMeta stored = fromJson(definition.getDslJson()).meta();
                startScopeType = stored.startScopeType();
                startScopeRefs = stored.startScopeRefs();
            } catch (RuntimeException ignored) {
                // 忽略损坏 JSON，按无发起范围回显
            }
        }
        return new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta(
                        definition.getTitle(),
                        definition.getCategory(),
                        definition.getUrgency(),
                        definition.getDefKey(),
                        WorkflowDslCompat.CURRENT_VERSION,
                        normalizeStartScopeType(startScopeType),
                        StringUtils.hasText(startScopeRefs) ? startScopeRefs.trim() : null),
                sortedNodes.stream()
                        .map(n -> new WorkflowDsl.WorkflowDslNode(
                                n.getNodeCode(),
                                n.getNodeType(),
                                n.getNodeName(),
                                n.getAssigneeType(),
                                n.getAssigneeRef(),
                                n.getSlaHours(),
                                n.getApproveMode(),
                                n.getConfigJson()))
                        .toList(),
                sortedEdges.stream()
                        .map(e -> new WorkflowDsl.WorkflowDslEdge(
                                e.getFromNode(),
                                e.getToNode(),
                                e.getConditionExpr(),
                                e.getIsDefault() != null && e.getIsDefault() == 1))
                        .toList());
    }

    /**
     * 序列化 DSL 为 JSON 字符串。
     *
     * @param dsl DSL
     * @return JSON
     */
    public String toJson(WorkflowDsl dsl) {
        try {
            return jsonMapper.writeValueAsString(dsl);
        } catch (JacksonException ex) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_DSL_INVALID,
                    "result.WORKFLOW_DSL_INVALID",
                    "流程 DSL 校验失败：序列化失败",
                    "序列化失败");
        }
    }

    /**
     * 反序列化 DSL JSON。
     *
     * @param json JSON
     * @return DSL
     */
    public WorkflowDsl fromJson(String json) {
        return dslCompat.upgradeFromJson(json);
    }

    /**
     * 规范化节点类型大小写（写入前），并戳记当前 DSL 版本。
     *
     * @param dsl 原始 DSL
     * @return 规范化后的 DSL
     */
    public WorkflowDsl normalize(WorkflowDsl dsl) {
        WorkflowDsl stamped = dslCompat.stampCurrentVersion(dsl);
        validator.validate(stamped);
        List<WorkflowDsl.WorkflowDslNode> nodes = stamped.nodes().stream()
                .map(n -> {
                    String type = n.type().trim().toUpperCase(Locale.ROOT);
                    return new WorkflowDsl.WorkflowDslNode(
                            n.code(),
                            type,
                            n.name(),
                            n.assigneeType() == null
                                    ? null
                                    : n.assigneeType().trim().toUpperCase(Locale.ROOT),
                            normalizeAssigneeRef(n.assigneeType(), n.assigneeRef()),
                            n.slaHours(),
                            WorkflowStatuses.NODE_APPROVE.equals(type)
                                    ? normalizeApproveMode(n.approveMode())
                                    : null,
                            normalizeConfigJson(n.config()));
                })
                .toList();
        WorkflowDsl.WorkflowDslMeta meta = stamped.meta();
        String urgency = meta.urgency() == null ? null : meta.urgency().trim();
        if (urgency != null && urgency.isEmpty()) {
            urgency = null;
        }
        if (urgency == null) {
            urgency = "NORMAL";
        }
        List<WorkflowDsl.WorkflowDslEdge> edges = stamped.edges().stream()
                .map(e -> new WorkflowDsl.WorkflowDslEdge(
                        e.from(),
                        e.to(),
                        StringUtils.hasText(e.conditionExpr()) ? e.conditionExpr().trim() : null,
                        e.defaultEdge()))
                .toList();
        return new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta(
                        meta.title().trim(),
                        meta.category(),
                        urgency,
                        meta.defKey(),
                        WorkflowDslCompat.CURRENT_VERSION,
                        normalizeStartScopeType(meta.startScopeType()),
                        StringUtils.hasText(meta.startScopeRefs()) ? meta.startScopeRefs().trim() : null),
                nodes,
                edges);
    }

    /**
     * 规范化发起范围类型；空则 ALL。
     *
     * @param startScopeType 原始值
     * @return ALL / DEPT / POSITION / USER
     */
    private static String normalizeStartScopeType(String startScopeType) {
        if (!StringUtils.hasText(startScopeType)) {
            return "ALL";
        }
        String normalized = startScopeType.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "ALL", "DEPT", "POSITION", "USER" -> normalized;
            default -> "ALL";
        };
    }

    /**
     * 规范化办理策略；空则 SINGLE。
     *
     * @param approveMode 原始值
     * @return 大写策略
     */
    private static String normalizeApproveMode(String approveMode) {
        if (!StringUtils.hasText(approveMode)) {
            return WorkflowStatuses.APPROVE_MODE_SINGLE;
        }
        return approveMode.trim().toUpperCase(Locale.ROOT);
    }

    /**
     * 规范化节点配置 JSON；空白视为 null。
     *
     * @param config 原始配置
     * @return 规范化字符串
     */
    private static String normalizeConfigJson(String config) {
        if (!StringUtils.hasText(config)) {
            return null;
        }
        return config.trim();
    }

    /**
     * 规范化审批人引用：MANAGER 空值落为 STARTER。
     *
     * @param assigneeType 类型
     * @param assigneeRef  原始引用
     * @return 规范化引用
     */
    private static String normalizeAssigneeRef(String assigneeType, String assigneeRef) {
        String type = StringUtils.hasText(assigneeType)
                ? assigneeType.trim().toUpperCase(Locale.ROOT)
                : null;
        if (WorkflowStatuses.ASSIGNEE_MANAGER.equals(type)) {
            if (!StringUtils.hasText(assigneeRef)) {
                return WorkflowStatuses.MANAGER_REF_STARTER;
            }
            return assigneeRef.trim().toUpperCase(Locale.ROOT);
        }
        return assigneeRef;
    }

    /**
     * 结构化转换结果。
     *
     * @param nodes 节点
     * @param edges 边
     */
    public record ConvertedGraph(List<FlowDefNode> nodes, List<FlowDefEdge> edges) {
    }
}
