package com.mtfm.deadman.system.domain.role;

import com.mtfm.deadman.system.entity.SysRole;

import java.util.List;
import java.util.Map;

/**
 * 角色权限点能力：校验、覆盖、计数，并在权限变化后失效用户权限缓存。
 */
public interface RolePermissionComponent {

    /**
     * 统计每个角色已落库的权限点数量。
     *
     * @return 角色 ID 到权限点数量
     */
    Map<Long, Long> countByRole();

    /**
     * 权限目录中的权限点总数。超级管理员的展示数量使用该值。
     *
     * @return 目录规模
     */
    long catalogSize();

    /**
     * 读取角色当前权限点。超级管理员返回目录中的全部权限点。
     *
     * @param role 角色
     * @return 权限点编码
     */
    List<String> codesOf(SysRole role);

    /**
     * 覆盖角色权限点并失效全部用户权限缓存。
     *
     * @param roleId          角色 ID
     * @param permissionCodes 新的权限点，空列表表示清空
     * @return 相对原权限点的增删
     */
    List<PermissionChange> replace(Long roleId, List<String> permissionCodes);

    /**
     * 写入权限点并失效全部用户权限缓存，不计算差异。用于新建角色。
     *
     * @param roleId          角色 ID
     * @param permissionCodes 权限点
     */
    void write(Long roleId, List<String> permissionCodes);

    /**
     * 删除角色下的全部权限点，不失效缓存。调用方在成员关系一并清理后再失效。
     *
     * @param roleId 角色 ID
     */
    void clear(Long roleId);

    /**
     * 失效全部用户的权限缓存。
     */
    void evictAll();

    /**
     * 一条权限点变更。
     *
     * @param kind 变更类型，added 或 removed
     * @param code 权限点编码
     */
    record PermissionChange(String kind, String code) {
    }
}
