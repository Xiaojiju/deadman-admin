package com.mtfm.deadman.system.domain.role;

import com.mtfm.deadman.common.spi.UserRoleAssignment;
import com.mtfm.deadman.system.models.request.role.BatchRoleUsersRequest;
import com.mtfm.deadman.system.entity.SysRole;

import java.util.List;
import java.util.Map;

/**
 * 角色成员能力：用户与角色的绑定、超管不变量，以及按角色统计人数。
 * <p>
 * 注册和引导只依赖 {@link UserRoleAssignment}。管理端批量绑定使用本接口的扩展方法。
 */
public interface RoleMembershipComponent extends UserRoleAssignment {

    /**
     * 统计每个角色下未删除用户的数量。
     *
     * @return 角色 ID 到人数
     */
    Map<Long, Long> countUsersByRole();

    /**
     * 删除某角色下的全部用户绑定，不逐个失效缓存。角色删除由配置场景统一失效。
     *
     * @param roleId 角色 ID
     */
    void removeLinksByRole(Long roleId);

    /**
     * 向角色追加用户。已绑定的用户跳过。
     *
     * @param roleId  角色 ID
     * @param request 批量用户请求，可为空
     * @return 绑定结果
     */
    RoleUserBindResult addUsers(Long roleId, BatchRoleUsersRequest request);

    /**
     * 从角色解绑用户。解绑超级管理员时保留至少一名超管。
     *
     * @param roleId  角色 ID
     * @param request 批量用户请求，可为空
     * @return 解绑结果
     */
    RoleUserUnbindResult removeUsers(Long roleId, BatchRoleUsersRequest request);

    /**
     * 追加绑定的结果。
     *
     * @param role      角色
     * @param added     本次新绑定的用户 ID
     * @param requested 请求中去重后的用户数
     */
    record RoleUserBindResult(SysRole role, List<Long> added, int requested) {
    }

    /**
     * 解绑的结果。
     *
     * @param role    角色
     * @param removed 实际解绑的用户 ID
     */
    record RoleUserUnbindResult(SysRole role, List<Long> removed) {
    }
}
