package com.mtfm.deadman.component.process.archive;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;

import lombok.RequiredArgsConstructor;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 归档快照多版本读路由：按 schemaVersion 反序列化，禁止用新结构覆盖旧快照含义。
 */
@Component
@RequiredArgsConstructor
public class ArchiveSnapshotRouter {

    private final JsonMapper jsonMapper;
    private final WorkflowArchiveSnapshotFactory snapshotFactory;

    /**
     * 解析归档 JSON 为对应版本快照对象。
     *
     * @param schemaVersion 库表记录的版本（可与 JSON 内字段交叉校验）
     * @param snapshotJson  冻结 JSON
     * @return 版本化快照（{@link ArchiveSnapshotV1} 或 {@link ArchiveSnapshotV2}）
     */
    public Object parse(Integer schemaVersion, String snapshotJson) {
        if (!StringUtils.hasText(snapshotJson)) {
            throw archiveCorrupt("快照 JSON 为空");
        }
        int version = resolveVersion(schemaVersion, snapshotJson);
        if (version == WorkflowArchiveSnapshotFactory.SCHEMA_VERSION_V1) {
            return snapshotFactory.fromJsonV1(snapshotJson);
        }
        if (version == WorkflowArchiveSnapshotFactory.SCHEMA_VERSION) {
            return snapshotFactory.fromJsonV2(snapshotJson);
        }
        throw archiveCorrupt("不支持的归档 Schema 版本: " + version);
    }

    /**
     * 仅读取 schemaVersion 字段，不完整反序列化。
     *
     * @param snapshotJson JSON
     * @return 版本号；缺省按 1
     */
    public int peekVersion(String snapshotJson) {
        return resolveVersion(null, snapshotJson);
    }

    private int resolveVersion(Integer columnVersion, String snapshotJson) {
        int jsonVersion = 1;
        try {
            JsonNode root = jsonMapper.readTree(snapshotJson);
            if (root != null && root.path("schemaVersion").isNumber()) {
                jsonVersion = root.get("schemaVersion").asInt();
            }
        } catch (JacksonException ex) {
            throw archiveCorrupt("快照 JSON 无法解析");
        }
        if (columnVersion != null && columnVersion > 0 && !columnVersion.equals(jsonVersion)) {
            throw archiveCorrupt(
                    "归档 schemaVersion 不一致: column=" + columnVersion + ", json=" + jsonVersion);
        }
        return columnVersion != null && columnVersion > 0 ? columnVersion : jsonVersion;
    }

    private static BusinessException archiveCorrupt(String detail) {
        return new BusinessException(
                WorkflowErrorCodes.WORKFLOW_ARCHIVE_SCHEMA_UNSUPPORTED,
                "result.WORKFLOW_ARCHIVE_SCHEMA_UNSUPPORTED",
                "归档快照无法解析：" + detail,
                detail);
    }
}
