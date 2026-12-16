package com.mtfm.deadman.component.process.models.response;

import java.util.List;

/**
 * 流程定义审批人目录：从 DSL 扫描 USER / ROLE 引用后由服务端批量补全展示信息。
 *
 * @param users 用户审批人摘要
 * @param roles 角色审批人摘要
 */
public record FlowDefinitionAssigneeCatalogResponse(
        List<FlowAssigneeUserResponse> users,
        List<FlowAssigneeRoleResponse> roles) {
}
