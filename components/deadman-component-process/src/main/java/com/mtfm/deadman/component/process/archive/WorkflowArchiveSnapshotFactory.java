package com.mtfm.deadman.component.process.archive;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Component;

import com.mtfm.deadman.extension.workflow.entity.FlowDefinition;
import com.mtfm.deadman.extension.workflow.entity.FlowInstance;
import com.mtfm.deadman.extension.workflow.entity.FlowTask;
import com.mtfm.deadman.extension.workflow.entity.FlowVar;

import lombok.RequiredArgsConstructor;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * 组装并序列化归档快照（写入 v2；读取 v1/v2）。
 */
@Component
@RequiredArgsConstructor
public class WorkflowArchiveSnapshotFactory {

    /** 当前写入版本 */
    public static final int SCHEMA_VERSION = 2;
    /** 兼容读取的 v1 */
    public static final int SCHEMA_VERSION_V1 = 1;

    private static final DateTimeFormatter ISO_LOCAL = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final JsonMapper jsonMapper;

    /**
     * 构建 v2 快照对象。
     *
     * @param instance   终态实例
     * @param definition 定义
     * @param tasks      任务列表（按时间升序）
     * @param variables  变量列表
     * @param nicknames  用户昵称
     * @param archivedAt 归档时间
     * @return 快照
     */
    public ArchiveSnapshotV2 build(
            FlowInstance instance,
            FlowDefinition definition,
            List<FlowTask> tasks,
            List<FlowVar> variables,
            Map<Long, String> nicknames,
            LocalDateTime archivedAt) {
        List<ArchiveSnapshotV1.TimelineItem> timeline = tasks.stream()
                .map(task -> new ArchiveSnapshotV1.TimelineItem(
                        str(task.getId()),
                        task.getNodeCode(),
                        task.getNodeName(),
                        str(task.getAssigneeUserId()),
                        nicknames.get(task.getAssigneeUserId()),
                        task.getStatus(),
                        task.getCommentText(),
                        format(task.getDueTime()),
                        format(task.getCompletedAt()),
                        format(task.getCreateTime())))
                .toList();
        List<ArchiveSnapshotV2.VariableItem> varItems = variables == null
                ? List.of()
                : variables.stream()
                        .map(v -> new ArchiveSnapshotV2.VariableItem(
                                v.getScope(), v.getNodeCode(), v.getVarKey(), v.getVarValue()))
                        .toList();
        return new ArchiveSnapshotV2(
                SCHEMA_VERSION,
                format(archivedAt),
                new ArchiveSnapshotV1.InstanceBlock(
                        str(instance.getId()),
                        instance.getBizNo(),
                        instance.getStatus(),
                        str(instance.getStarterUserId()),
                        nicknames.get(instance.getStarterUserId()),
                        format(instance.getStartedAt()),
                        format(instance.getEndedAt()),
                        instance.getFormJson()),
                new ArchiveSnapshotV1.DefinitionBlock(
                        str(definition.getId()),
                        definition.getDefKey(),
                        definition.getVersion(),
                        definition.getTitle(),
                        definition.getCategory(),
                        definition.getUrgency()),
                timeline,
                varItems);
    }

    /**
     * 序列化 v2。
     *
     * @param snapshot 快照
     * @return JSON
     */
    public String toJson(ArchiveSnapshotV2 snapshot) {
        try {
            return jsonMapper.writeValueAsString(snapshot);
        } catch (JacksonException ex) {
            throw new IllegalStateException("归档快照序列化失败", ex);
        }
    }

    /**
     * 反序列化 v1（只读兼容）。
     *
     * @param json JSON
     * @return 快照
     */
    public ArchiveSnapshotV1 fromJsonV1(String json) {
        try {
            return jsonMapper.readValue(json, ArchiveSnapshotV1.class);
        } catch (JacksonException ex) {
            throw new IllegalStateException("归档快照反序列化失败", ex);
        }
    }

    /**
     * 反序列化 v2。
     *
     * @param json JSON
     * @return 快照
     */
    public ArchiveSnapshotV2 fromJsonV2(String json) {
        try {
            return jsonMapper.readValue(json, ArchiveSnapshotV2.class);
        } catch (JacksonException ex) {
            throw new IllegalStateException("归档快照反序列化失败", ex);
        }
    }

    private static String format(LocalDateTime time) {
        return time == null ? null : ISO_LOCAL.format(time);
    }

    private static String str(Long value) {
        return value == null ? null : Objects.toString(value);
    }
}
