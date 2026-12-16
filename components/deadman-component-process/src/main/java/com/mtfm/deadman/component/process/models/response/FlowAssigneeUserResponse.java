package com.mtfm.deadman.component.process.models.response;

/**
 * 流程定义 DSL 中引用的审批人用户展示摘要。
 *
 * @param id                   用户主键
 * @param userCode             用户编码
 * @param nickname             昵称
 * @param username             主登录名（可空）
 * @param avatarFileId         头像文件 ID（可空）
 * @param primaryDepartmentName 主部门名称（可空）
 * @param primaryPositionName   主职位名称（可空）
 */
public record FlowAssigneeUserResponse(
        Long id,
        String userCode,
        String nickname,
        String username,
        Long avatarFileId,
        String primaryDepartmentName,
        String primaryPositionName) {
}
