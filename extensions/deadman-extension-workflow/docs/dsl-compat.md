# 画布 DSL 兼容升级

兼容逻辑仅允许出现在 `WorkflowDslCompat` / `WorkflowDslConverter`，禁止业务代码散落 JSON 判空。

## 当前版本

`meta.dslVersion = 1`（`WorkflowDslCompat.CURRENT_VERSION`）。

缺省或 `< 1` 的历史 JSON 在 `fromJson` 时自动升级。

## v0 → v1 规则

| 旧写法 | 升级后 |
|--------|--------|
| 节点 `type=APPROVAL` / `TASK` | `APPROVE` |
| 节点 `decisionMode` | `approveMode` |
| 边 `default` | `defaultEdge` |
| 缺 `meta.dslVersion` | 写为 `1` |

更高版本号（`> CURRENT`）拒绝解析，避免静默降级。
