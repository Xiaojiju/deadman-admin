# deadman-extension-workflow

业务无关的**持久化审批流程引擎内核**：流程定义版本、DSL 转换、串行运行时与 SPI。

**不含** REST API、RBAC 权限贡献；管理端产品面见 [`deadman-component-process`](../../components/deadman-component-process/)。

与 [`deadman-extension-flow-logic`](../deadman-extension-flow-logic/) 的边界：

| 模块 | 职责 |
|------|------|
| `flow-logic` | 进程内 FilterChain 编排，无表、无待办 |
| `workflow` | 定义/实例/任务落库与节点编排运行时 |

## 三层模型

1. **结构化运行表**：`flow_definition` / `flow_def_node` / `flow_def_edge` / `flow_instance` / `flow_task`
2. **执行态表**：`flow_token`（ACTIVE/WAIT/CONSUMED/CANCELLED）、`flow_var`（INSTANCE/NODE 作用域）、`flow_outbox`（SERVICE 出站）
3. **画布 DSL JSON**：仅存 `dsl_json`；引擎运行时**不读** DSL
4. **归档快照**：表结构可在 schema 中预留；**自动归档与查询属组件高级能力**（见 `deadman-component-process`）

字段演进：只追加、不改语义、不删除；枚举只增不删。

## 引擎能力

- 节点：`START` / `APPROVE` / `GATEWAY`（互斥） / `INCLUSIVE`（包含） / `PARALLEL` / `JOIN` / `SERVICE` / `END`
- 拓扑：串行单链 + 互斥网关（出边条件 SpEL，变量域为 `form` 字段 + INSTANCE 变量 + 上游节点输出，必须恰好一条默认边）+ 包含网关（命中条件边可同时激活，皆未命中走默认边，汇同一 `JOIN`）+ 受限并行（`PARALLEL` 多出到 APPROVE/SERVICE，各分支汇同一 `JOIN`）；禁止环与嵌套并行
- **并行分支形状限制（已知边界）**：每个分支只能是**单个节点**且出边唯一、直连同一 `JOIN`；不支持"分支内多节点链"或"分支内再设网关"。该限制由 `WorkflowDslValidator#validateParallelJoinShape` 与 `EdgeRouter#requireJoinOfBranches` 双处保证，校验期即拒绝。
- **多节点分支：暂缓**（2026-12-02 决定）。根因是 `FlowTokenService#releaseWaitAtNode` 在串行推进时"原地重生"ACTIVE 令牌（`insert(..., null, null)`），丢弃了 `parent_token_key` 与 `join_node`，导致分支第二个节点无法参与兄弟计数。若后续要支持，只需重生令牌时保留这两个字段并放开校验形状，预估 0.5 人日，风险集中在校验器。
- 审批策略：`approveMode=SINGLE|ALL|ANY`（单签 / 会签 / 或签）；驳回一票否决（并行任一分支驳回取消同胞待办）
- 运行时运维：待办转办（原任务 `TRANSFERRED` 留痕 + 同节点新建目标 PENDING）；抄送（`task_kind=CC`，`CC_UNREAD`/`CC_READ`，不进办理时间轴与归档 v1）；后加签（同节点插入 `APPROVE/PENDING`，`source_task_id` 指向源任务；SINGLE/ALL 有剩余审批待办则等待；ANY 拒绝加签）
- 审批人 SPI：默认 `USER`（支持逗号多 ID）；`ROLE` / `MANAGER`（发起人部门主管，`assigneeRef=STARTER`）由 support 提供
- SERVICE 节点：出站入队（`flow_outbox`）+ 异步唤醒；请求体支持 `${var}` 模板，响应可按 `outputAs`/`outputPath` 写入 INSTANCE 变量；失败重试、超时回收 RUNNING、FAILED 可重投/跳过
- 终态仅发 `onInstanceEnded` 事件；**不**内嵌归档（由 `deadman-component-process` 监听并落 `flow_archive`）
- DSL 兼容：`meta.dslVersion` + `WorkflowDslCompat`（见 `docs/dsl-compat.md`）
- 服务：`WorkflowDefinitionService`（仅运行时读已发布拓扑）、`WorkflowRuntimeService`、`WorkflowAdvanceEngine`、`WorkflowInstanceRuntime`、`WorkflowQueryService`、`FlowTokenService`、`FlowVarService`、`WorkflowOutboxService`
- 草稿 / 发布 / 发布审计：在 `deadman-component-process`（`ProcessDefinitionService`）

## 装配

```xml
<dependency>
    <groupId>com.mtfm</groupId>
    <artifactId>deadman-extension-workflow</artifactId>
</dependency>
```

```yaml
deadman:
  plugin:
    workflow:
      enabled: true
```

管理端 API / 权限请同时引入 `deadman-component-process`（及可选 `deadman-support-admin-workflow`）。
