package com.mtfm.deadman.component.process.service;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.common.spi.UserAudienceBridge;
import com.mtfm.deadman.extension.workflow.dsl.WorkflowDsl;
import com.mtfm.deadman.extension.workflow.dsl.WorkflowDslConverter;
import com.mtfm.deadman.extension.workflow.entity.FlowDefinition;
import com.mtfm.deadman.extension.workflow.service.WorkflowDefinitionService;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;

import lombok.RequiredArgsConstructor;

/**
 * 流程发起范围校验：按 DSL meta 的部门/岗位/用户限制是否允许当前用户发起。
 */
@Component
@RequiredArgsConstructor
public class ProcessStartScopeGuard {

    private final WorkflowDefinitionService workflowDefinitionService;
    private final WorkflowDslConverter dslConverter;
    private final Optional<UserAudienceBridge> userAudienceBridge;

    /**
     * 校验发起人是否落在已发布定义的适用发起范围内。
     *
     * @param defKey        定义键
     * @param starterUserId 发起人用户 ID
     */
    public void assertAllowed(String defKey, Long starterUserId) {
        FlowDefinition definition = workflowDefinitionService.requirePublishedByKey(defKey);
        WorkflowDsl dsl = resolveDsl(definition);
        String scopeType = normalizeScopeType(dsl.meta().startScopeType());
        if ("ALL".equals(scopeType)) {
            return;
        }
        if (starterUserId == null) {
            deny();
        }
        List<Long> refs = parseRefs(dsl.meta().startScopeRefs());
        if (refs.isEmpty()) {
            deny();
        }
        UserAudienceBridge bridge = userAudienceBridge.orElse(null);
        if (bridge == null) {
            // 无组织 SPI 时不做硬拦截，避免测试/精简组装误伤
            return;
        }
        boolean allowed = switch (scopeType) {
            case "USER" -> bridge.findActiveUserIds(refs).contains(starterUserId);
            case "DEPT" -> bridge.findActiveUserIdsByDepartmentIds(refs).contains(starterUserId);
            case "POSITION" -> bridge.findActiveUserIdsByPositionIds(refs).contains(starterUserId);
            default -> true;
        };
        if (!allowed) {
            deny();
        }
    }

    private WorkflowDsl resolveDsl(FlowDefinition definition) {
        if (StringUtils.hasText(definition.getDslJson())) {
            return dslConverter.fromJson(definition.getDslJson());
        }
        return dslConverter.toDsl(
                definition,
                workflowDefinitionService.listNodes(definition.getId()),
                workflowDefinitionService.listEdges(definition.getId()));
    }

    private static String normalizeScopeType(String raw) {
        if (!StringUtils.hasText(raw)) {
            return "ALL";
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "ALL", "DEPT", "POSITION", "USER" -> normalized;
            default -> "ALL";
        };
    }

    private static List<Long> parseRefs(String raw) {
        if (!StringUtils.hasText(raw)) {
            return List.of();
        }
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .map(token -> {
                    try {
                        return Long.parseLong(token);
                    } catch (NumberFormatException ex) {
                        return null;
                    }
                })
                .filter(Objects::nonNull)
                .distinct()
                .toList();
    }

    private static void deny() {
        throw new BusinessException(
                WorkflowErrorCodes.WORKFLOW_START_SCOPE_DENIED,
                "result.WORKFLOW_START_SCOPE_DENIED",
                "当前用户不在该流程的适用发起范围内");
    }
}
