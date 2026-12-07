package com.mtfm.deadman.extension.workflow.dsl;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;

import lombok.RequiredArgsConstructor;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * 画布 DSL 兼容升级：历史 JSON → 当前规范，再交给校验/转换。
 * <p>当前规范版本 {@link #CURRENT_VERSION}；缺省或更低版本按规则原地升级。
 */
@Component
@RequiredArgsConstructor
public class WorkflowDslCompat {

    /** 当前画布 DSL 规范版本。 */
    public static final int CURRENT_VERSION = 1;

    private final JsonMapper jsonMapper;

    /**
     * 解析并升级到当前版本。
     *
     * @param json 原始 DSL JSON
     * @return 升级后的 DSL
     */
    public WorkflowDsl upgradeFromJson(String json) {
        if (!StringUtils.hasText(json)) {
            throw dslInvalid("JSON 为空");
        }
        try {
            JsonNode root = jsonMapper.readTree(json);
            ObjectNode upgraded = upgradeTree(root);
            return jsonMapper.treeToValue(upgraded, WorkflowDsl.class);
        } catch (JacksonException | IllegalArgumentException ex) {
            throw dslInvalid("JSON 无法解析或兼容升级失败");
        }
    }

    /**
     * 对已反序列化对象补齐 meta.dslVersion（写入前）。
     *
     * @param dsl 原始 DSL
     * @return 带版本号的 DSL
     */
    public WorkflowDsl stampCurrentVersion(WorkflowDsl dsl) {
        WorkflowDsl.WorkflowDslMeta meta = dsl.meta();
        Integer version = meta.dslVersion() == null ? CURRENT_VERSION : meta.dslVersion();
        return new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta(
                        meta.title(),
                        meta.category(),
                        meta.urgency(),
                        meta.defKey(),
                        version,
                        meta.startScopeType(),
                        meta.startScopeRefs()),
                dsl.nodes(),
                dsl.edges());
    }

    ObjectNode upgradeTree(JsonNode root) {
        if (root == null || !root.isObject()) {
            throw dslInvalid("根节点必须是对象");
        }
        ObjectNode object = (ObjectNode) root.deepCopy();
        ObjectNode meta = object.has("meta") && object.get("meta").isObject()
                ? (ObjectNode) object.get("meta")
                : object.putObject("meta");
        int fromVersion = meta.path("dslVersion").isNumber() ? meta.get("dslVersion").asInt() : 0;
        if (fromVersion > CURRENT_VERSION) {
            throw dslInvalid("不支持的 DSL 版本: " + fromVersion);
        }
        if (fromVersion < 1) {
            upgradeLegacyToV1(object);
        }
        meta.put("dslVersion", CURRENT_VERSION);
        return object;
    }

    /**
     * 遗留画布 → v1：节点类型别名、边 default 字段、decisionMode → approveMode。
     */
    private void upgradeLegacyToV1(ObjectNode root) {
        JsonNode nodesNode = root.get("nodes");
        if (nodesNode instanceof ArrayNode nodes) {
            for (JsonNode node : nodes) {
                if (!(node instanceof ObjectNode object)) {
                    continue;
                }
                if (object.has("type") && object.get("type").isString()) {
                    String type = object.get("type").asString().trim();
                    if ("APPROVAL".equalsIgnoreCase(type) || "TASK".equalsIgnoreCase(type)) {
                        object.put("type", "APPROVE");
                    }
                }
                if (!object.has("approveMode") && object.has("decisionMode")) {
                    object.put("approveMode", object.get("decisionMode").asString());
                    object.remove("decisionMode");
                }
            }
        }
        JsonNode edgesNode = root.get("edges");
        if (edgesNode instanceof ArrayNode edges) {
            for (JsonNode edge : edges) {
                if (!(edge instanceof ObjectNode object)) {
                    continue;
                }
                if (!object.has("defaultEdge") && object.has("default")) {
                    object.put("defaultEdge", object.get("default").asBoolean(false));
                    object.remove("default");
                }
            }
        }
    }

    private static BusinessException dslInvalid(String detail) {
        return new BusinessException(
                WorkflowErrorCodes.WORKFLOW_DSL_INVALID,
                "result.WORKFLOW_DSL_INVALID",
                "流程 DSL 校验失败：" + detail,
                detail);
    }
}
