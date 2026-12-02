# deadman-support-admin-workflow

管理端与 `deadman-extension-workflow` 的桥接：

| 解析器 | assigneeType | assigneeRef | 行为 |
|--------|--------------|-------------|------|
| `RolePoolAssigneeResolver` | `ROLE` | 角色编码 | 返回该角色下用户 |
| `DeptManagerAssigneeResolver` | `MANAGER` | `STARTER`（可空） | 按发起人主部门（否则首个部门）取 `managerUserId`；本级为空则沿上级部门向上找 |

展示名补全在 `deadman-component-process`（`UserDisplayBridge`），不在本模块。

```yaml
deadman:
  support:
    admin-workflow:
      enabled: true
```
