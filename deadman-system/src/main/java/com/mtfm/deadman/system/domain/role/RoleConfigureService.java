package com.mtfm.deadman.system.domain.role;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mtfm.deadman.common.constants.SysRoleCodes;
import com.mtfm.deadman.common.page.PageResponse;
import com.mtfm.deadman.system.models.params.role.RolePageQuery;
import com.mtfm.deadman.system.models.request.role.AssignRolePermissionsRequest;
import com.mtfm.deadman.system.models.request.role.CreateRoleRequest;
import com.mtfm.deadman.system.models.request.role.SaveRoleConfigurationRequest;
import com.mtfm.deadman.system.models.request.role.UpdateRoleRequest;
import com.mtfm.deadman.system.entity.SysRole;
import com.mtfm.deadman.system.service.AdminChangeLog;
import com.mtfm.deadman.system.models.response.role.RoleDetailResponse;
import com.mtfm.deadman.system.models.response.role.RoleSummaryResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * 角色配置场景：组合角色底座、权限组件和审计组件。
 * 删除角色时还要清掉成员绑定，因此同时使用成员组件，但不查询成员展示。
 */
@Service
@RequiredArgsConstructor
public class RoleConfigureService {

    private final RoleCrudService roleCrudService;
    private final RolePermissionComponent rolePermissionComponent;
    private final RoleAuditComponent roleAuditComponent;
    private final RoleMembershipComponent roleMembershipComponent;

    /**
     * 获取全部角色，附带人数和权限点数量（不含权限码明细）。
     *
     * @return 全部角色
     */
    public List<RoleSummaryResponse> listRoles() {
        Map<Long, Long> userCounts = roleMembershipComponent.countUsersByRole();
        Map<Long, Long> permissionCounts = rolePermissionComponent.countByRole();
        long catalogCount = rolePermissionComponent.catalogSize();
        return roleCrudService.listOrdered().stream()
                .map(role -> toSummary(role, userCounts.getOrDefault(role.getId(), 0L),
                        SysRoleCodes.SUPER_ADMIN.equals(role.getRoleCode())
                                ? catalogCount : permissionCounts.getOrDefault(role.getId(), 0L)))
                .toList();
    }

    /**
     * 分页查询角色摘要（不含权限码明细，详情请走 getRoleDetail）。
     *
     * @param query 分页与筛选
     * @return 角色分页
     */
    public PageResponse<RoleSummaryResponse> pageRoles(RolePageQuery query) {
        RolePageQuery safe = query == null ? new RolePageQuery() : query;
        Page<SysRole> page = roleCrudService.page(safe);
        Map<Long, Long> userCounts = roleMembershipComponent.countUsersByRole();
        Map<Long, Long> permissionCounts = rolePermissionComponent.countByRole();
        long catalogCount = rolePermissionComponent.catalogSize();
        List<RoleSummaryResponse> records = page.getRecords().stream()
                .map(role -> toSummary(role, userCounts.getOrDefault(role.getId(), 0L),
                        SysRoleCodes.SUPER_ADMIN.equals(role.getRoleCode())
                                ? catalogCount : permissionCounts.getOrDefault(role.getId(), 0L)))
                .toList();
        return PageResponse.of(records, page.getTotal(), safe);
    }

    /**
     * 获取角色详情。
     *
     * @param roleId 角色 ID
     * @return 角色详情
     */
    public RoleDetailResponse getRoleDetail(Long roleId) {
        SysRole role = roleCrudService.require(roleId);
        return toDetail(role, rolePermissionComponent.codesOf(role));
    }

    /**
     * 创建角色并写入权限点。
     *
     * @param request 创建角色请求
     * @return 角色详情
     */
    @Transactional(rollbackFor = Exception.class)
    public RoleDetailResponse createRole(CreateRoleRequest request) {
        SysRole role = roleCrudService.create(request);
        rolePermissionComponent.write(role.getId(), request.permissionCodes());
        roleAuditComponent.record(role.getRoleName(), role.getRoleCode(), "新建角色",
                List.of(new AdminChangeLog.Change("added", role.getRoleName())));
        return getRoleDetail(role.getId());
    }

    /**
     * 更新角色资料。
     *
     * @param roleId  角色 ID
     * @param request 更新角色请求
     * @return 角色详情
     */
    @Transactional(rollbackFor = Exception.class)
    public RoleDetailResponse updateRole(Long roleId, UpdateRoleRequest request) {
        RoleCrudService.RoleUpdateResult result = roleCrudService.update(roleId, request);
        SysRole role = result.role();
        if (result.statusChanged()) {
            roleAuditComponent.record(role.getRoleName(), role.getRoleCode(), "启停用切换",
                    List.of(new AdminChangeLog.Change("changed", role.getStatus() == 1 ? "启用" : "停用")));
        }
        if (result.profileChanged()) {
            roleAuditComponent.record(role.getRoleName(), role.getRoleCode(), "基础资料",
                    List.of(new AdminChangeLog.Change("changed", "角色名称或描述已修改")));
        }
        rolePermissionComponent.evictAll();
        return getRoleDetail(roleId);
    }

    /**
     * 删除角色，并清理权限点与成员绑定。
     *
     * @param roleId 角色 ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteRole(Long roleId) {
        SysRole role = roleCrudService.require(roleId);
        roleCrudService.delete(role);
        roleAuditComponent.record(role.getRoleName(), role.getRoleCode(), "删除角色",
                List.of(new AdminChangeLog.Change("removed", role.getRoleName())));
        rolePermissionComponent.clear(roleId);
        roleMembershipComponent.removeLinksByRole(roleId);
        rolePermissionComponent.evictAll();
    }

    /**
     * 覆盖角色权限点。
     *
     * @param roleId  角色 ID
     * @param request 权限点请求
     * @return 角色详情
     */
    @Transactional(rollbackFor = Exception.class)
    public RoleDetailResponse assignRolePermissions(Long roleId, AssignRolePermissionsRequest request) {
        SysRole role = roleCrudService.require(roleId);
        List<AdminChangeLog.Change> changes = rolePermissionComponent.replace(roleId, request.permissionCodes())
                .stream()
                .map(change -> new AdminChangeLog.Change(change.kind(), change.code()))
                .toList();
        roleAuditComponent.record(role.getRoleName(), role.getRoleCode(), "权限点调整", changes);
        return getRoleDetail(roleId);
    }

    /**
     * 在同一事务中保存角色资料及权限。
     *
     * @param roleId  角色 ID
     * @param request 配置请求
     * @return 保存后的角色详情
     */
    @Transactional(rollbackFor = Exception.class)
    public RoleDetailResponse saveConfiguration(Long roleId, SaveRoleConfigurationRequest request) {
        updateRole(roleId, new UpdateRoleRequest(request.roleName(), request.description(), request.status()));
        return assignRolePermissions(roleId, new AssignRolePermissionsRequest(request.permissionCodes()));
    }

    private RoleDetailResponse toDetail(SysRole role, List<String> permissionCodes) {
        return new RoleDetailResponse(
                role.getId(),
                role.getRoleCode(),
                role.getRoleName(),
                role.getDescription(),
                role.getStatus(),
                role.getSystemBuiltin() != null && role.getSystemBuiltin() == 1,
                permissionCodes);
    }

    private RoleSummaryResponse toSummary(SysRole role, long userCount, long permissionCount) {
        return new RoleSummaryResponse(
                role.getId(),
                role.getRoleCode(),
                role.getRoleName(),
                role.getDescription(),
                role.getStatus(),
                role.getSystemBuiltin() != null && role.getSystemBuiltin() == 1,
                userCount,
                permissionCount);
    }
}
