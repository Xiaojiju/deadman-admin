package com.mtfm.deadman.extension.workflow.runtime;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;

import lombok.RequiredArgsConstructor;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * 解析 APPROVE 节点退回白名单（config.rejectTargets）。
 */
@Component
@RequiredArgsConstructor
public class ApproveRejectConfigParser {

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final JsonMapper jsonMapper;

    /**
     * 读取退回目标白名单；无 config 或无字段时返回空列表。
     *
     * @param configJson 节点配置
     * @param nodeCode   节点编码
     * @param dslMode    true 时非法 JSON 抛 DSL 异常
     * @return 目标节点编码列表（已去空）
     */
    public List<String> parseRejectTargets(String configJson, String nodeCode, boolean dslMode) {
        if (!StringUtils.hasText(configJson)) {
            return List.of();
        }
        Map<String, Object> map;
        try {
            map = jsonMapper.readValue(configJson, MAP_TYPE);
        } catch (RuntimeException ex) {
            throw fail(dslMode, "APPROVE config JSON 非法: " + nodeCode);
        }
        if (map == null || map.isEmpty()) {
            return List.of();
        }
        Object raw = map.get("rejectTargets");
        if (raw == null) {
            return List.of();
        }
        if (!(raw instanceof List<?> list)) {
            throw fail(dslMode, "APPROVE rejectTargets 须为数组: " + nodeCode);
        }
        List<String> targets = new ArrayList<>();
        for (Object item : list) {
            if (!(item instanceof String code) || !StringUtils.hasText(code)) {
                throw fail(dslMode, "APPROVE rejectTargets 项须为非空字符串: " + nodeCode);
            }
            targets.add(code.trim());
        }
        return Collections.unmodifiableList(targets);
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
                WorkflowErrorCodes.WORKFLOW_REJECT_TARGET_INVALID,
                "result.WORKFLOW_REJECT_TARGET_INVALID",
                "退回目标无效：" + detail,
                detail);
    }
}
