package com.mtfm.deadman.system.controller;

import com.mtfm.deadman.common.result.Result;
import com.mtfm.deadman.common.page.PageParam;
import com.mtfm.deadman.common.page.PageResponse;
import com.mtfm.deadman.system.entity.SysAdminChange;
import com.mtfm.deadman.system.service.AdminChangeLog;
import com.mtfm.deadman.system.models.params.role.RolePageQuery;
import com.mtfm.deadman.system.models.request.role.AssignRolePermissionsRequest;
import com.mtfm.deadman.system.models.request.role.BatchRoleUsersRequest;
import com.mtfm.deadman.system.models.request.role.CreateRoleRequest;
import com.mtfm.deadman.system.models.request.role.SaveRoleConfigurationRequest;
import com.mtfm.deadman.system.models.request.role.UpdateRoleRequest;
import com.mtfm.deadman.system.domain.role.RoleConfigureService;
import com.mtfm.deadman.system.domain.role.RoleMemberService;
import com.mtfm.deadman.system.models.response.role.RoleDetailResponse;
import com.mtfm.deadman.system.models.response.role.RoleSummaryResponse;
import com.mtfm.deadman.system.models.response.role.RoleUserResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 角色与权限分配管理接口。
 */
@RestController
@RequestMapping("/api/roles")
@RequiredArgsConstructor
public class RoleController {

    private final RoleConfigureService roleConfigureService;
    private final RoleMemberService roleMemberService;
    private final AdminChangeLog changeLog;

    @GetMapping("/audit")
    @PreAuthorize("hasAuthority('role:list:read')")
    public Result<PageResponse<SysAdminChange>> audit(@Valid PageParam query) {
        return Result.ok(changeLog.page("role", query));
    }

    /**
     * 角色分页列表（仅摘要，不含权限码；详情请调用 {@code GET /{roleId}}）。
     *
     * @param query 分页与筛选
     * @return 角色分页
     */
    @GetMapping("/page")
    @PreAuthorize("hasAuthority('role:list:read')")
    public Result<PageResponse<RoleSummaryResponse>> page(@Valid RolePageQuery query) {
        return Result.ok(roleConfigureService.pageRoles(query));
    }

    /**
     * 角色列表（全量摘要，供选择器；不含权限码明细）。
     *
     * @return 角色列表
     */
    @GetMapping
    @PreAuthorize("hasAuthority('role:list:read')")
    public Result<List<RoleSummaryResponse>> list() {
        return Result.ok(roleConfigureService.listRoles());
    }

    /**
     * 角色详情
     *
     * @param roleId 角色ID
     * @return 角色详情
     */
    @GetMapping("/{roleId}")
    @PreAuthorize("hasAuthority('role:list:read')")
    public Result<RoleDetailResponse> detail(@PathVariable Long roleId) {
        return Result.ok(roleConfigureService.getRoleDetail(roleId));
    }

    /**
     * 创建角色
     *
     * @param request 创建角色请求
     * @return 创建角色
     */
    @PostMapping
    @PreAuthorize("hasAuthority('role:create')")
    public Result<RoleDetailResponse> create(@Valid @RequestBody CreateRoleRequest request) {
        return Result.ok(roleConfigureService.createRole(request));
    }

    /**
     * 更新角色
     *
     * @param roleId  角色ID
     * @param request 更新角色请求
     * @return 更新角色
     */
    @PutMapping("/{roleId}")
    @PreAuthorize("hasAuthority('role:update')")
    public Result<RoleDetailResponse> update(@PathVariable Long roleId, @Valid @RequestBody UpdateRoleRequest request) {
        return Result.ok(roleConfigureService.updateRole(roleId, request));
    }

    /**
     * 同时保存角色资料和权限，避免分两次请求造成部分成功。
     * @param roleId 角色 ID
     * @param request 角色配置
     * @return 保存后的配置
     */
    @PutMapping("/{roleId}/configuration")
    @PreAuthorize("hasAuthority('role:update') and hasAuthority('role:permission:assign')")
    public Result<RoleDetailResponse> saveConfiguration(
            @PathVariable Long roleId, @Valid @RequestBody SaveRoleConfigurationRequest request) {
        return Result.ok(roleConfigureService.saveConfiguration(roleId, request));
    }

    /**
     * 删除角色
     *
     * @param roleId 角色ID
     * @return 删除角色
     */
    @DeleteMapping("/{roleId}")
    @PreAuthorize("hasAuthority('role:delete')")
    public Result<Void> delete(@PathVariable Long roleId) {
        roleConfigureService.deleteRole(roleId);
        return Result.ok();
    }

    /**
     * 分配角色权限
     *
     * @param roleId  角色ID
     * @param request 分配角色权限请求
     * @return 分配角色权限
     */
    @PutMapping("/{roleId}/permissions")
    @PreAuthorize("hasAuthority('role:permission:assign')")
    public Result<RoleDetailResponse> assignPermissions(
            @PathVariable Long roleId, @Valid @RequestBody AssignRolePermissionsRequest request) {
        return Result.ok(roleConfigureService.assignRolePermissions(roleId, request));
    }

    /**
     * 查询角色已绑定用户。
     *
     * @param roleId 角色 ID
     * @return 角色用户列表
     */
    @GetMapping("/{roleId}/users")
    @PreAuthorize("hasAuthority('role:list:read')")
    public Result<List<RoleUserResponse>> listUsers(@PathVariable Long roleId) {
        return Result.ok(roleMemberService.listRoleUsers(roleId));
    }

    /**
     * 向角色追加绑定用户（已存在则跳过）。
     *
     * @param roleId  角色 ID
     * @param request 批量用户请求
     * @return 空响应
     */
    @PostMapping("/{roleId}/users")
    @PreAuthorize("hasAuthority('role:user:assign')")
    public Result<Void> addUsers(
            @PathVariable Long roleId, @Valid @RequestBody BatchRoleUsersRequest request) {
        roleMemberService.addUsersToRole(roleId, request);
        return Result.ok();
    }

    /**
     * 从角色批量解绑用户。
     *
     * @param roleId  角色 ID
     * @param request 批量用户请求
     * @return 空响应
     */
    @DeleteMapping("/{roleId}/users")
    @PreAuthorize("hasAuthority('role:user:assign')")
    public Result<Void> removeUsers(
            @PathVariable Long roleId, @Valid @RequestBody BatchRoleUsersRequest request) {
        roleMemberService.removeUsersFromRole(roleId, request);
        return Result.ok();
    }
}
