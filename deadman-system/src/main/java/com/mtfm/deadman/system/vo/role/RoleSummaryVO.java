package com.mtfm.deadman.system.vo.role;

/**
 * 角色列表摘要。
 * 
 * @param id              角色主键{@link SysRole#id}
 * @param roleCode        角色编码{@link SysRole#roleCode}
 * @param roleName        角色名称{@link SysRole#roleName}
 * @param description     角色描述{@link SysRole#description}
 * @param status          角色状态{@link SysRole#status}
 * @param userCount       该角色关联的未删除用户数量
 * @param permissionCount 角色当前拥有的权限数量
 * @param systemBuiltin   是否系统内置{@link SysRole#systemBuiltin}
 */
public record RoleSummaryVO(
        Long id,
        String roleCode,
        String roleName,
        String description,
        Integer status,
        boolean systemBuiltin,
        long userCount,
        long permissionCount) {
}
