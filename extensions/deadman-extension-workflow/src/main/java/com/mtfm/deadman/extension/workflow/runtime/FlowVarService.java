package com.mtfm.deadman.extension.workflow.runtime;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.mtfm.deadman.extension.workflow.entity.FlowVar;
import com.mtfm.deadman.extension.workflow.mapper.FlowVarMapper;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;

import lombok.RequiredArgsConstructor;
import tools.jackson.databind.json.JsonMapper;

/**
 * 流程变量读写与条件变量装配。
 */
@Service
@RequiredArgsConstructor
public class FlowVarService {

    private final FlowVarMapper flowVarMapper;
    private final JsonMapper jsonMapper;

    /**
     * 发起时写入表单变量（INSTANCE.form）。
     *
     * @param instanceId 实例
     * @param formJson   表单 JSON
     */
    public void seedForm(Long instanceId, String formJson) {
        upsert(instanceId, WorkflowStatuses.VAR_SCOPE_INSTANCE, null, WorkflowStatuses.VAR_KEY_FORM,
                formJson == null ? "{}" : formJson);
    }

    /**
     * 写入或更新变量。
     *
     * @param instanceId 实例
     * @param scope      作用域
     * @param nodeCode   节点（NODE 作用域必填）
     * @param key        键
     * @param value      值
     */
    public void upsert(Long instanceId, String scope, String nodeCode, String key, String value) {
        String normalizedNode = StringUtils.hasText(nodeCode) ? nodeCode.trim() : "";
        flowVarMapper.upsert(FlowVar.builder()
                .id(IdWorker.getId())
                .instanceId(instanceId)
                .scope(scope)
                .nodeCode(normalizedNode)
                .varKey(key)
                .varValue(value)
                .build());
    }

    /**
     * 读取实例级变量 Map（key → 原始字符串值）。
     *
     * @param instanceId 实例
     * @return 变量表
     */
    public Map<String, String> loadInstanceVars(Long instanceId) {
        List<FlowVar> list = flowVarMapper.selectList(new LambdaQueryWrapper<FlowVar>()
                .eq(FlowVar::getInstanceId, instanceId)
                .eq(FlowVar::getScope, WorkflowStatuses.VAR_SCOPE_INSTANCE));
        Map<String, String> map = new LinkedHashMap<>();
        for (FlowVar var : list) {
            map.put(var.getVarKey(), var.getVarValue());
        }
        return map;
    }

    /**
     * 装配条件/载荷可读变量（命名空间，不再摊平字段到根）：
     * {@code form} ← INSTANCE.form；{@code vars} ← 其余 INSTANCE；{@code nodes} ← NODE 响应。
     *
     * @param instanceId 实例
     * @return 可放入 SpEL / 模板的变量表（只读视图）
     */
    public Map<String, Object> conditionVars(Long instanceId) {
        Map<String, Object> formNs = new LinkedHashMap<>();
        Map<String, Object> varsNs = new LinkedHashMap<>();
        Map<String, Object> nodesNs = new LinkedHashMap<>();

        List<FlowVar> instanceVars = flowVarMapper.selectList(new LambdaQueryWrapper<FlowVar>()
                .eq(FlowVar::getInstanceId, instanceId)
                .eq(FlowVar::getScope, WorkflowStatuses.VAR_SCOPE_INSTANCE)
                .orderByAsc(FlowVar::getId));
        for (FlowVar var : instanceVars) {
            Object parsed = parseValue(var.getVarValue());
            if (WorkflowStatuses.VAR_KEY_FORM.equals(var.getVarKey())) {
                if (parsed instanceof Map<?, ?> formMap) {
                    formNs.putAll(toObjectMap(formMap));
                }
                continue;
            }
            varsNs.put(var.getVarKey(), parsed);
        }

        List<FlowVar> nodeVars = flowVarMapper.selectList(new LambdaQueryWrapper<FlowVar>()
                .eq(FlowVar::getInstanceId, instanceId)
                .eq(FlowVar::getScope, WorkflowStatuses.VAR_SCOPE_NODE)
                .orderByAsc(FlowVar::getId));
        for (FlowVar var : nodeVars) {
            if (!StringUtils.hasText(var.getNodeCode())) {
                continue;
            }
            Object parsed = parseValue(var.getVarValue());
            if (WorkflowStatuses.VAR_KEY_SERVICE_RESPONSE.equals(var.getVarKey())) {
                nodesNs.put(var.getNodeCode(), parsed);
            } else {
                nodesNs.putIfAbsent(var.getNodeCode(), parsed);
            }
        }

        Map<String, Object> root = new LinkedHashMap<>();
        root.put(WorkflowStatuses.VAR_NS_FORM, Collections.unmodifiableMap(formNs));
        root.put(WorkflowStatuses.VAR_NS_VARS, Collections.unmodifiableMap(varsNs));
        root.put(WorkflowStatuses.VAR_NS_NODES, Collections.unmodifiableMap(nodesNs));
        return Collections.unmodifiableMap(root);
    }

    /**
     * 落库服务响应：始终写 NODE.serviceResponse；若配置了 outputAs，则按 outputPath 提取写入 INSTANCE。
     *
     * @param instanceId   实例
     * @param nodeCode     节点
     * @param responseBody 响应原文
     * @param outputAs     INSTANCE 变量键（可空）
     * @param outputPath   JSON 点路径（可空=整段）
     */
    public void writeServiceResponse(
            Long instanceId, String nodeCode, String responseBody, String outputAs, String outputPath) {
        upsert(
                instanceId,
                WorkflowStatuses.VAR_SCOPE_NODE,
                nodeCode,
                WorkflowStatuses.VAR_KEY_SERVICE_RESPONSE,
                responseBody == null ? "" : responseBody);
        if (!StringUtils.hasText(outputAs)) {
            return;
        }
        Object root = parseValue(responseBody);
        Object extracted = extractPath(root, outputPath);
        upsert(
                instanceId,
                WorkflowStatuses.VAR_SCOPE_INSTANCE,
                null,
                outputAs.trim(),
                toJson(extracted));
    }

    /**
     * 将值序列化为 JSON 字符串。
     *
     * @param value 值
     * @return JSON
     */
    public String toJson(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof String str) {
            // 已是 JSON 原文则原样；否则当字符串字面量
            String trimmed = str.trim();
            if ((trimmed.startsWith("{") && trimmed.endsWith("}"))
                    || (trimmed.startsWith("[") && trimmed.endsWith("]"))
                    || "null".equals(trimmed)
                    || "true".equals(trimmed)
                    || "false".equals(trimmed)
                    || looksLikeNumber(trimmed)) {
                return trimmed;
            }
            try {
                return jsonMapper.writeValueAsString(str);
            } catch (RuntimeException ex) {
                return "\"" + str.replace("\"", "\\\"") + "\"";
            }
        }
        try {
            return jsonMapper.writeValueAsString(value);
        } catch (RuntimeException ex) {
            return String.valueOf(value);
        }
    }

    private Object parseValue(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        String trimmed = raw.trim();
        try {
            if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
                return jsonMapper.readValue(trimmed, Object.class);
            }
            if ("null".equals(trimmed)) {
                return null;
            }
            if ("true".equals(trimmed) || "false".equals(trimmed)) {
                return Boolean.parseBoolean(trimmed);
            }
            if (looksLikeNumber(trimmed)) {
                if (trimmed.contains(".") || trimmed.contains("e") || trimmed.contains("E")) {
                    return Double.parseDouble(trimmed);
                }
                try {
                    return Long.parseLong(trimmed);
                } catch (NumberFormatException ex) {
                    return Double.parseDouble(trimmed);
                }
            }
            // 尝试作为 JSON 字符串
            return jsonMapper.readValue(trimmed, Object.class);
        } catch (RuntimeException ex) {
            return raw;
        }
    }

    private static Object extractPath(Object root, String path) {
        if (!StringUtils.hasText(path)) {
            return root;
        }
        Object current = root;
        for (String segment : path.split("\\.")) {
            if (!StringUtils.hasText(segment)) {
                continue;
            }
            if (!(current instanceof Map<?, ?> map)) {
                return null;
            }
            current = map.get(segment.trim());
        }
        return current;
    }

    private static void mergeObjectFields(Map<String, Object> target, Map<?, ?> source) {
        for (Map.Entry<?, ?> entry : source.entrySet()) {
            if (entry.getKey() instanceof String key && StringUtils.hasText(key)) {
                target.put(key, entry.getValue());
            }
        }
    }

    private static Map<String, Object> toObjectMap(Map<?, ?> source) {
        Map<String, Object> map = new LinkedHashMap<>();
        mergeObjectFields(map, source);
        return map;
    }

    private static boolean looksLikeNumber(String value) {
        if (!StringUtils.hasText(value)) {
            return false;
        }
        int i = 0;
        if (value.charAt(0) == '-' || value.charAt(0) == '+') {
            i = 1;
        }
        boolean digit = false;
        for (; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c >= '0' && c <= '9') {
                digit = true;
                continue;
            }
            if (c == '.' || c == 'e' || c == 'E') {
                continue;
            }
            return false;
        }
        return digit;
    }

}

