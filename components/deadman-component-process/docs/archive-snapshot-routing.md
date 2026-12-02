# 归档 Schema 多版本路由

## 原则

- 归档快照一旦写入只读；禁止用新结构覆盖旧 `schemaVersion` 含义。
- 新结构必须新增版本号（v2、v3…），与 v1 **并存**。
- 读路径统一走 `ArchiveSnapshotRouter`：按库表 `schema_version` 与 JSON 内 `schemaVersion` 交叉校验后反序列化。

## 当前支持

| schemaVersion | 类型 | 工厂 |
|---------------|------|------|
| `1` | `ArchiveSnapshotV1` | `WorkflowArchiveSnapshotFactory` |

未知版本抛 `WORKFLOW_ARCHIVE_SCHEMA_UNSUPPORTED`。

## 演进步骤（将来）

1. 新增 `ArchiveSnapshotV2` + 独立工厂，**不改** v1 字段语义。
2. 在 `ArchiveSnapshotRouter.parse` 增加 `case 2`。
3. 新归档写入使用新版本；历史行保持原版本。
4. 详情 VO 的 `snapshot` 为版本化对象（`Object`），客户端按 `schemaVersion` 分支展示。
