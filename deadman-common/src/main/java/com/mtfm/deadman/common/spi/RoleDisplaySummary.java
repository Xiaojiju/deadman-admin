package com.mtfm.deadman.common.spi;

/**
 * 跨模块角色展示摘要，供流程预览等场景按编码批量补全名称。
 *
 * @param roleId   角色主键
 * @param roleCode 角色编码
 * @param roleName 角色名称
 */
public record RoleDisplaySummary(
        Long roleId,
        String roleCode,
        String roleName) {
}
