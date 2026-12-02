# 流程归档快照 Schema v1

定稿后原则上不改语义；后续若必须演进，新增 `schemaVersion` 并并存，禁止覆盖旧快照结构含义。

## 顶层

| 字段 | 类型 | 说明 |
|------|------|------|
| `schemaVersion` | number | 固定 `1` |
| `archivedAt` | string | ISO 本地时间 `yyyy-MM-dd'T'HH:mm:ss` |
| `instance` | object | 实例快照 |
| `definition` | object | 发起时绑定的模板版本快照 |
| `timeline` | array | 任务办理链路（按创建时间升序） |

## instance

`id`, `bizNo`, `status`, `starterUserId`, `starterNickname`, `startedAt`, `endedAt`, `formJson`

## definition

`id`, `defKey`, `version`, `title`, `category`, `urgency`

## timeline[]

`taskId`, `nodeCode`, `nodeName`, `assigneeUserId`, `assigneeNickname`, `status`, `comment`, `dueTime`, `completedAt`, `createTime`

## 生成时机

实例进入 `COMPLETED` 或 `REJECTED` 时，由引擎同事务写入 `flow_archive`；已存在则跳过（幂等）。
