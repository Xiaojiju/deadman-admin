package com.mtfm.deadman.component.process.models.response;

/**
 * 流程定义 DSL 中引用的审批角色展示摘要。
 *
 * @param id       角色主键
 * @param roleCode 角色编码
 * @param roleName 角色名称
 */
public record FlowAssigneeRoleResponse(
        Long id,
        String roleCode,
        String roleName) {
}
