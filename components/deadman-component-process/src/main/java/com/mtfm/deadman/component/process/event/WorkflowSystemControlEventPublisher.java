package com.mtfm.deadman.component.process.event;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.mtfm.deadman.extension.workflow.entity.FlowDefinition;
import com.mtfm.deadman.extension.workflow.entity.FlowInstance;
import com.mtfm.deadman.extension.workflow.entity.FlowTask;
import com.mtfm.deadman.extension.workflow.service.WorkflowDefinitionService;
import com.mtfm.deadman.extension.workflow.spi.WorkflowEventListener;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 审批通过后扫描表单系统控件并发布对应业务事件。
 * <p>
 * 依赖已有的 {@link WorkflowEventListener#onTaskCompleted} 钩子，不侵入推进内核。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WorkflowSystemControlEventPublisher implements WorkflowEventListener {

    private final ApplicationEventPublisher applicationEventPublisher;
    private final WorkflowDefinitionService workflowDefinitionService;
    private final JsonMapper jsonMapper;

    /**
     * 审批任务通过时，若定义表单含系统控件则触发业务事件。
     *
     * @param instance 实例
     * @param task     已办任务
     */
    @Override
    public void onTaskCompleted(FlowInstance instance, FlowTask task) {
        if (instance == null || task == null) {
            return;
        }
        if (!WorkflowStatuses.TASK_APPROVED.equals(task.getStatus())) {
            return;
        }
        publishForInstance(instance);
    }

    private void publishForInstance(FlowInstance instance) {
        FlowDefinition definition;
        try {
            definition = workflowDefinitionService.requireDefinitionPublic(instance.getDefinitionId());
        } catch (RuntimeException ex) {
            log.warn("系统控件事件跳过：定义不存在 instanceId={}", instance.getId());
            return;
        }
        List<SystemField> fields = parseSystemFields(definition.getFormSchemaJson());
        if (fields.isEmpty()) {
            return;
        }
        Map<String, Object> formValues = parseForm(instance.getFormJson());
        for (SystemField field : fields) {
            applicationEventPublisher.publishEvent(new WorkflowSystemControlEvent(
                    this,
                    field.controlType(),
                    instance.getId(),
                    instance.getBizNo(),
                    instance.getDefKey(),
                    instance.getDefVersion(),
                    field.key(),
                    field.triggerEvent(),
                    formValues));
            log.info(
                    "已发布系统控件业务事件 control={}, instanceId={}, bizNo={}, field={}, trigger={}",
                    field.controlType(),
                    instance.getId(),
                    instance.getBizNo(),
                    field.key(),
                    field.triggerEvent());
        }
    }

    private List<SystemField> parseSystemFields(String formSchemaJson) {
        if (!StringUtils.hasText(formSchemaJson)) {
            return List.of();
        }
        try {
            JsonNode root = jsonMapper.readTree(formSchemaJson);
            JsonNode fields = root.path("fields");
            if (!fields.isArray()) {
                return List.of();
            }
            List<SystemField> result = new ArrayList<>();
            for (JsonNode field : fields) {
                String control = text(field, "systemControl");
                String type = text(field, "type");
                if (!StringUtils.hasText(control)) {
                    control = mapTypeToControl(type);
                }
                if (!StringUtils.hasText(control)) {
                    continue;
                }
                String key = text(field, "key");
                if (!StringUtils.hasText(key)) {
                    continue;
                }
                result.add(new SystemField(key, control.toUpperCase(), text(field, "triggerEvent")));
            }
            return result;
        } catch (Exception ex) {
            log.warn("解析表单 Schema 失败: {}", ex.getMessage());
            return List.of();
        }
    }

    private static String mapTypeToControl(String type) {
        if (!StringUtils.hasText(type)) {
            return null;
        }
        return switch (type) {
            case "system_starter" -> "STARTER";
            case "system_dept" -> "DEPT";
            case "system_biz_no" -> "BIZ_NO";
            case "system_biz_trigger" -> "BIZ_TRIGGER";
            default -> null;
        };
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseForm(String formJson) {
        if (!StringUtils.hasText(formJson)) {
            return Collections.emptyMap();
        }
        try {
            Map<String, Object> map = jsonMapper.readValue(formJson, LinkedHashMap.class);
            return map == null ? Collections.emptyMap() : map;
        } catch (Exception ex) {
            return Collections.emptyMap();
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        String text = value.asString();
        return StringUtils.hasText(text) ? text : null;
    }

    private record SystemField(String key, String controlType, String triggerEvent) {
    }
}
