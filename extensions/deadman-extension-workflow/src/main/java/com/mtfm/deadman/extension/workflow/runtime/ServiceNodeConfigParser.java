package com.mtfm.deadman.extension.workflow.runtime;

import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.config.WorkflowPluginProperties;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;

import lombok.RequiredArgsConstructor;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * 解析并校验 SERVICE 节点 config_json。
 */
@Component
@RequiredArgsConstructor
public class ServiceNodeConfigParser {

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final JsonMapper jsonMapper;
    private final WorkflowPluginProperties properties;
    private final ServiceUrlGuard serviceUrlGuard;

    /**
     * 解析配置；非法时抛出 DSL 校验异常。
     *
     * @param configJson 节点配置 JSON
     * @param nodeCode   节点编码（用于错误信息）
     * @return 规范化配置
     */
    public ServiceNodeConfig parseForDsl(String configJson, String nodeCode) {
        return parse(configJson, nodeCode, true);
    }

    /**
     * 运行时解析；非法时抛出服务调用失败。
     *
     * @param configJson 节点配置 JSON
     * @param nodeCode   节点编码
     * @return 规范化配置
     */
    public ServiceNodeConfig parseForRuntime(String configJson, String nodeCode) {
        return parse(configJson, nodeCode, false);
    }

    private ServiceNodeConfig parse(String configJson, String nodeCode, boolean dslMode) {
        if (!StringUtils.hasText(configJson)) {
            throw fail(dslMode, "SERVICE 须配置 config.url: " + nodeCode);
        }
        Map<String, Object> map;
        try {
            map = jsonMapper.readValue(configJson, MAP_TYPE);
        } catch (RuntimeException ex) {
            throw fail(dslMode, "SERVICE config JSON 非法: " + nodeCode);
        }
        if (map == null || map.isEmpty()) {
            throw fail(dslMode, "SERVICE config 不能为空: " + nodeCode);
        }
        Object urlObj = map.get("url");
        if (!(urlObj instanceof String url) || !StringUtils.hasText(url)) {
            throw fail(dslMode, "SERVICE 须配置 config.url: " + nodeCode);
        }
        String trimmedUrl = url.trim();
        try {
            URI uri = URI.create(trimmedUrl);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            if (!"http".equals(scheme) && !"https".equals(scheme)) {
                throw fail(dslMode, "SERVICE url 仅支持 http/https: " + nodeCode);
            }
            serviceUrlGuard.assertAllowed(uri, dslMode);
        } catch (IllegalArgumentException ex) {
            throw fail(dslMode, "SERVICE url 非法: " + nodeCode);
        }

        String method = "POST";
        Object methodObj = map.get("method");
        if (methodObj instanceof String rawMethod && StringUtils.hasText(rawMethod)) {
            String normalized = ServiceHttpMethods.normalizeOrNull(rawMethod);
            if (normalized == null) {
                throw fail(dslMode, "SERVICE 仅支持 " + ServiceHttpMethods.ALLOWED + ": " + nodeCode);
            }
            method = normalized;
        }

        Integer timeoutMs = null;
        Object timeoutObj = map.get("timeoutMs");
        if (timeoutObj instanceof Number number) {
            timeoutMs = number.intValue();
        } else if (timeoutObj instanceof String rawTimeout && StringUtils.hasText(rawTimeout)) {
            try {
                timeoutMs = Integer.parseInt(rawTimeout.trim());
            } catch (NumberFormatException ex) {
                throw fail(dslMode, "SERVICE timeoutMs 非法: " + nodeCode);
            }
        }
        int max = Math.max(1, properties.getService().getMaxTimeoutMs());
        int defaults = Math.max(1, properties.getService().getDefaultTimeoutMs());
        if (timeoutMs == null) {
            timeoutMs = defaults;
        }
        if (timeoutMs < 1 || timeoutMs > max) {
            throw fail(dslMode, "SERVICE timeoutMs 须在 1.." + max + ": " + nodeCode);
        }

        Map<String, Object> request = null;
        Object requestObj = map.get("request");
        if (requestObj instanceof Map<?, ?> rawRequest) {
            request = copyStringKeyedMap(rawRequest);
        } else if (requestObj != null) {
            throw fail(dslMode, "SERVICE request 须为 JSON 对象: " + nodeCode);
        }

        String outputAs = stringOrNull(map.get("outputAs"));
        String outputPath = stringOrNull(map.get("outputPath"));
        if (StringUtils.hasText(outputAs) && outputAs.length() > 64) {
            throw fail(dslMode, "SERVICE outputAs 过长: " + nodeCode);
        }
        if (StringUtils.hasText(outputPath) && outputPath.length() > 256) {
            throw fail(dslMode, "SERVICE outputPath 过长: " + nodeCode);
        }

        List<String> shareVars = parseShareVars(map.get("shareVars"), nodeCode, dslMode);

        return new ServiceNodeConfig(trimmedUrl, method, timeoutMs, request, outputAs, outputPath, shareVars);
    }

    /**
     * 序列化为持久化 JSON。
     *
     * @param config 配置
     * @return JSON 字符串
     */
    public String toJson(ServiceNodeConfig config) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("url", config.url());
            body.put("method", config.method());
            body.put("timeoutMs", config.timeoutMs());
            if (config.request() != null && !config.request().isEmpty()) {
                body.put("request", config.request());
            }
            if (StringUtils.hasText(config.outputAs())) {
                body.put("outputAs", config.outputAs());
            }
            if (StringUtils.hasText(config.outputPath())) {
                body.put("outputPath", config.outputPath());
            }
            if (config.shareVars() != null && !config.shareVars().isEmpty()) {
                body.put("shareVars", config.shareVars());
            }
            return jsonMapper.writeValueAsString(body);
        } catch (RuntimeException ex) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_DSL_INVALID,
                    "result.WORKFLOW_DSL_INVALID",
                    "流程 DSL 校验失败：SERVICE 配置序列化失败",
                    "SERVICE 配置序列化失败");
        }
    }

    private static List<String> parseShareVars(Object raw, String nodeCode, boolean dslMode) {
        if (raw == null) {
            return List.of();
        }
        if (!(raw instanceof List<?> list)) {
            throw fail(dslMode, "SERVICE shareVars 须为数组: " + nodeCode);
        }
        List<String> keys = new ArrayList<>();
        for (Object item : list) {
            if (!(item instanceof String key) || !StringUtils.hasText(key)) {
                throw fail(dslMode, "SERVICE shareVars 项须为非空字符串: " + nodeCode);
            }
            keys.add(key.trim());
        }
        return Collections.unmodifiableList(keys);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> copyStringKeyedMap(Map<?, ?> raw) {
        Map<String, Object> copy = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : raw.entrySet()) {
            if (!(entry.getKey() instanceof String key) || !StringUtils.hasText(key)) {
                continue;
            }
            Object value = entry.getValue();
            if (value instanceof Map<?, ?> nested) {
                copy.put(key, copyStringKeyedMap(nested));
            } else {
                copy.put(key, value);
            }
        }
        return Collections.unmodifiableMap(copy);
    }

    private static String stringOrNull(Object value) {
        if (value instanceof String raw && StringUtils.hasText(raw)) {
            return raw.trim();
        }
        return null;
    }

    private static BusinessException fail(boolean dslMode, String detail) {
        if (dslMode) {
            return new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_DSL_INVALID,
                    "result.WORKFLOW_DSL_INVALID",
                    "流程 DSL 校验失败：" + detail,
                    detail);
        }
        return new BusinessException(
                WorkflowErrorCodes.WORKFLOW_SERVICE_INVOKE_FAILED,
                "result.WORKFLOW_SERVICE_INVOKE_FAILED",
                "服务节点调用失败：" + detail,
                detail);
    }
}
