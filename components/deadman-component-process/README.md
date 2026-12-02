# deadman-component-process

管理端**流程中心**组件：在 [`deadman-extension-workflow`](../../extensions/deadman-extension-workflow/) 引擎之上提供 REST、RBAC 权限与用户展示补全。

## 职责

| 能力 | 说明 |
|------|------|
| REST | `/api/process/definitions|instances|tasks|archives` |
| 权限 | `process:*`（含 `archive:read/write`），经 `ProcessPermissionContributor` 注册 |
| 展示 | `UserDisplayWorkflowEnricher`（UserDisplayBridge） |
| 定义管理 | 草稿创建/编辑、发布（结构化落库）、发布语义审计（`ProcessDefinitionService`） |
| 归档 | 订阅引擎 `onInstanceEnded` 自动落 `flow_archive`；快照 v1/v2 与补档 API（见 `docs/archive-snapshot-*.md`） |
| 组件目录 | `code=process`，`apiPrefix=/api/process` |

引擎内核（DSL 校验转换 / 运行时推进）不在本模块；草稿、发布审计、归档等产品能力放在本组件。

## 装配

```xml
<dependency>
    <groupId>com.mtfm</groupId>
    <artifactId>deadman-extension-workflow</artifactId>
</dependency>
<dependency>
    <groupId>com.mtfm</groupId>
    <artifactId>deadman-component-process</artifactId>
</dependency>
<!-- 可选：ROLE 审批人 -->
<dependency>
    <groupId>com.mtfm</groupId>
    <artifactId>deadman-support-admin-workflow</artifactId>
</dependency>
```

```yaml
deadman:
  plugin:
    workflow:
      enabled: true
  component:
    process:
      enabled: true
  support:
    admin-workflow:
      enabled: true
```
