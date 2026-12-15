package com.mtfm.deadman.extension.workflow.support;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.mtfm.deadman.common.i18n.MessageSourceHolder;
import com.mtfm.deadman.extension.workflow.models.response.FlowFormFieldView;
import com.mtfm.deadman.extension.workflow.spi.WorkflowDisplayEnricher;

import lombok.RequiredArgsConstructor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 将 formJson + formSchemaJson 组装为可读表单字段视图；按 ID 批量解析用户与部门。
 */
@Component
@RequiredArgsConstructor
public class WorkflowFormDisplayAssembler {

    private final JsonMapper jsonMapper;
    private final WorkflowDisplayEnricher displayEnricher;

    /**
     * 组装表单展示字段。
     *
     * @param formJson       实例表单 JSON
     * @param formSchemaJson 定义表单 Schema JSON
     * @return 展示字段列表
     */
    public List<FlowFormFieldView> assemble(String formJson, String formSchemaJson) {
        Map<String, Object> form = parseForm(formJson);
        if (form.isEmpty()) {
            return List.of();
        }
        List<SchemaField> schemaFields = parseSchemaFields(formSchemaJson);
        Map<String, SchemaField> fieldByKey = new LinkedHashMap<>();
        for (SchemaField field : schemaFields) {
            fieldByKey.put(field.key(), field);
        }

        Set<Long> userIds = new LinkedHashSet<>();
        Set<Long> departmentIds = new LinkedHashSet<>();
        boolean hasSystemDept = schemaFields.stream().anyMatch(f -> "system_dept".equals(f.type()));

        for (SchemaField field : schemaFields) {
            Object raw = form.get(field.key());
            if (raw == null) {
                continue;
            }
            if ("user".equals(field.type())) {
                userIds.addAll(parseIds(raw));
            } else if ("department".equals(field.type()) || "system_dept".equals(field.type())) {
                departmentIds.addAll(parseIds(raw));
            }
        }
        Object starterDept = form.get("__starterDepartmentId");
        if (starterDept != null && !hasSystemDept) {
            departmentIds.addAll(parseIds(starterDept));
        }

        Map<Long, String> nicknames = displayEnricher.nicknamesByIds(userIds);
        Map<Long, String> departmentNames = displayEnricher.departmentNamesByIds(departmentIds);

        List<String> preferredKeys = schemaFields.stream().map(SchemaField::key).toList();
        List<String> restKeys = form.keySet().stream()
                .filter(key -> !preferredKeys.contains(key))
                .toList();
        List<String> orderedKeys = new ArrayList<>(preferredKeys.stream().filter(form::containsKey).toList());
        orderedKeys.addAll(restKeys);

        List<FlowFormFieldView> views = new ArrayList<>();
        for (String key : orderedKeys) {
            Object raw = form.get(key);
            if (key.startsWith("__")) {
                FlowFormFieldView meta = buildMetaField(key, raw, hasSystemDept, departmentNames);
                if (meta != null) {
                    views.add(meta);
                }
                continue;
            }
            SchemaField field = fieldByKey.get(key);
            String type = field != null ? field.type() : inferType(key);
            String label = field != null && StringUtils.hasText(field.label())
                    ? field.label()
                    : humanizeKey(key);
            String rawText = stringifyRaw(raw);
            String display = resolveDisplay(type, raw, field, nicknames, departmentNames);
            views.add(new FlowFormFieldView(
                    key,
                    label,
                    type == null ? "text" : type,
                    StringUtils.hasText(display) ? display : "—",
                    rawText));
        }
        return views;
    }

    private FlowFormFieldView buildMetaField(
            String key,
            Object raw,
            boolean hasSystemDept,
            Map<Long, String> departmentNames) {
        if ("__urgency".equals(key)) {
            String rawText = stringifyRaw(raw);
            return new FlowFormFieldView(
                    key,
                    MessageSourceHolder.resolve("workflow.form.urgency", "紧急程度"),
                    "meta",
                    formatUrgency(rawText),
                    rawText);
        }
        if ("__starterDepartmentId".equals(key)) {
            if (hasSystemDept) {
                return null;
            }
            String rawText = stringifyRaw(raw);
            return new FlowFormFieldView(
                    key,
                    MessageSourceHolder.resolve("workflow.form.starterDepartment", "发起部门"),
                    "meta",
                    resolveIdLabels(raw, departmentNames),
                    rawText);
        }
        return null;
    }

    private String resolveDisplay(
            String type,
            Object raw,
            SchemaField field,
            Map<Long, String> nicknames,
            Map<Long, String> departmentNames) {
        if ("user".equals(type)) {
            return resolveIdLabels(raw, nicknames);
        }
        if ("department".equals(type) || "system_dept".equals(type)) {
            return resolveIdLabels(raw, departmentNames);
        }
        if ("file".equals(type)) {
            return formatFile(raw);
        }
        if ("amount".equals(type)) {
            return formatAmount(raw);
        }
        if (field != null && field.options() != null && !field.options().isEmpty()) {
            return resolveOptions(raw, field.options());
        }
        if (looksLikeUrgencyKey(field != null ? field.key() : null) || looksLikeUrgencyKey(type)) {
            String text = stringifyRaw(raw);
            String mapped = formatUrgency(text);
            if (!Objects.equals(mapped, text)) {
                return mapped;
            }
        }
        return stringifyRaw(raw);
    }

    private String resolveIdLabels(Object raw, Map<Long, String> names) {
        List<Long> ids = parseIds(raw);
        if (ids.isEmpty()) {
            return stringifyRaw(raw);
        }
        List<String> labels = new ArrayList<>();
        for (Long id : ids) {
            String name = names.get(id);
            labels.add(StringUtils.hasText(name) ? name : String.valueOf(id));
        }
        return String.join("、", labels);
    }

    private String resolveOptions(Object raw, Map<String, String> options) {
        if (raw instanceof Collection<?> collection) {
            List<String> labels = new ArrayList<>();
            for (Object item : collection) {
                String key = String.valueOf(item);
                labels.add(options.getOrDefault(key, key));
            }
            return String.join("、", labels);
        }
        String key = stringifyRaw(raw);
        return options.getOrDefault(key, key);
    }

    private static String formatUrgency(String raw) {
        if (!StringUtils.hasText(raw)) {
            return "";
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "NORMAL", "常规" -> MessageSourceHolder.resolve("workflow.form.urgency.normal", "常规");
            case "IMPORTANT", "重要", "重要关注" ->
                    MessageSourceHolder.resolve("workflow.form.urgency.important", "重要");
            case "URGENT", "加急", "紧急阻断" ->
                    MessageSourceHolder.resolve("workflow.form.urgency.urgent", "加急");
            default -> raw;
        };
    }

    private static String formatFile(Object raw) {
        if (raw == null) {
            return "";
        }
        if (raw instanceof Collection<?> collection) {
            List<String> names = new ArrayList<>();
            for (Object item : collection) {
                String name = formatFile(item);
                if (StringUtils.hasText(name)) {
                    names.add(name);
                }
            }
            return String.join("、", names);
        }
        if (raw instanceof Map<?, ?> map) {
            Object name = firstNonNull(map.get("originalName"), map.get("fileName"), map.get("name"),
                    map.get("fileUrl"), map.get("url"));
            return name == null ? "" : String.valueOf(name);
        }
        return String.valueOf(raw).trim();
    }

    private static String formatAmount(Object raw) {
        if (raw == null) {
            return "";
        }
        String text = String.valueOf(raw).trim();
        if (!StringUtils.hasText(text)) {
            return "";
        }
        if (text.startsWith("¥") || text.startsWith("￥")) {
            return text;
        }
        return "¥" + text;
    }

    private static Object firstNonNull(Object... values) {
        for (Object value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private List<Long> parseIds(Object raw) {
        List<Long> ids = new ArrayList<>();
        if (raw == null) {
            return ids;
        }
        if (raw instanceof Collection<?> collection) {
            for (Object item : collection) {
                ids.addAll(parseIds(item));
            }
            return ids;
        }
        if (raw instanceof Map<?, ?> map) {
            Object candidate = firstNonNull(map.get("id"), map.get("userId"), map.get("departmentId"),
                    map.get("value"));
            return parseIds(candidate);
        }
        if (raw instanceof Number number) {
            ids.add(number.longValue());
            return ids;
        }
        String text = String.valueOf(raw).trim();
        if (!StringUtils.hasText(text)) {
            return ids;
        }
        for (String part : text.split("[,，\\s]+")) {
            if (!StringUtils.hasText(part)) {
                continue;
            }
            try {
                ids.add(Long.parseLong(part.trim()));
            } catch (NumberFormatException ignored) {
                // 非数字 ID，跳过
            }
        }
        return ids;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseForm(String formJson) {
        if (!StringUtils.hasText(formJson)) {
            return Map.of();
        }
        try {
            Map<String, Object> map = jsonMapper.readValue(formJson, LinkedHashMap.class);
            return map == null ? Map.of() : map;
        } catch (Exception ex) {
            return Map.of();
        }
    }

    private List<SchemaField> parseSchemaFields(String formSchemaJson) {
        if (!StringUtils.hasText(formSchemaJson)) {
            return List.of();
        }
        try {
            JsonNode root = jsonMapper.readTree(formSchemaJson);
            JsonNode fields = root.path("fields");
            if (!fields.isArray()) {
                return List.of();
            }
            List<SchemaField> result = new ArrayList<>();
            for (JsonNode field : fields) {
                String key = text(field, "key");
                if (!StringUtils.hasText(key)) {
                    continue;
                }
                Map<String, String> options = new LinkedHashMap<>();
                JsonNode optionNodes = field.path("options");
                if (optionNodes.isArray()) {
                    for (JsonNode option : optionNodes) {
                        String value = text(option, "value");
                        String label = text(option, "label");
                        if (StringUtils.hasText(value)) {
                            options.put(value, StringUtils.hasText(label) ? label : value);
                        }
                    }
                }
                result.add(new SchemaField(
                        key,
                        text(field, "label"),
                        text(field, "type"),
                        options));
            }
            return result;
        } catch (Exception ex) {
            return List.of();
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

    private static String stringifyRaw(Object raw) {
        if (raw == null) {
            return "";
        }
        if (raw instanceof Collection<?> || raw instanceof Map<?, ?>) {
            return String.valueOf(raw);
        }
        return String.valueOf(raw);
    }

    private static String inferType(String key) {
        if (!StringUtils.hasText(key)) {
            return "text";
        }
        if (looksLikeUrgencyKey(key)) {
            return "meta";
        }
        if (key.toLowerCase(Locale.ROOT).contains("file") || key.contains("附件")) {
            return "file";
        }
        if (key.toLowerCase(Locale.ROOT).contains("dept") || key.contains("部门")) {
            return "department";
        }
        if ((key.toLowerCase(Locale.ROOT).contains("user") || key.contains("报销") || key.contains("人员"))
                && !key.toLowerCase(Locale.ROOT).contains("username")) {
            return "user";
        }
        return "text";
    }

    private static boolean looksLikeUrgencyKey(String key) {
        if (!StringUtils.hasText(key)) {
            return false;
        }
        String lower = key.toLowerCase(Locale.ROOT);
        return lower.contains("urgency") || key.contains("紧急");
    }

    private static String humanizeKey(String key) {
        if ("__urgency".equals(key) || "urgency".equals(key)) {
            return MessageSourceHolder.resolve("workflow.form.urgency", "紧急程度");
        }
        if ("__starterDepartmentId".equals(key) || "starterDepartmentId".equals(key)) {
            return MessageSourceHolder.resolve("workflow.form.starterDepartment", "发起部门");
        }
        return key;
    }

    private record SchemaField(
            String key,
            String label,
            String type,
            Map<String, String> options) {
    }
}
