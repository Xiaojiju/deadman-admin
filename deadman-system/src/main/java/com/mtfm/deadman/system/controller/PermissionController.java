package com.mtfm.deadman.system.controller;

import com.mtfm.deadman.common.result.Result;
import com.mtfm.deadman.system.models.request.permission.UpdatePermissionGroupMetaRequest;
import com.mtfm.deadman.system.permission.SystemPermissions;
import com.mtfm.deadman.system.service.PermissionCatalogService;
import com.mtfm.deadman.system.models.response.permission.PermissionGroupResponse;
import com.mtfm.deadman.system.models.response.permission.PermissionItemResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 权限码目录（注册表只读，非菜单）。
 */
@RestController
@RequestMapping("/api/permissions")
@RequiredArgsConstructor
public class PermissionController {

    private final PermissionCatalogService permissionCatalogService;

    /**
     * 权限码目录（按分组）
     *
     * @return 权限码目录（按分组）
     */
    @GetMapping("/catalog")
    @PreAuthorize("hasAuthority('role:list:read')")
    public Result<List<PermissionGroupResponse>> catalog() {
        return Result.ok(permissionCatalogService.listAllGroups());
    }

    /**
     * 权限码列表（平铺）
     *
     * @return 权限码列表（平铺）
     */
    @GetMapping
    @PreAuthorize("hasAuthority('role:list:read')")
    public Result<List<PermissionItemResponse>> listFlat() {
        return Result.ok(permissionCatalogService.listAllPermissions());
    }

    /**
     * 更新权限组展示信息。只写名称、图标、排序和可见性，不改权限码。
     *
     * @param code    权限组编码
     * @param request 展示信息
     * @return 合并后的权限组
     */
    @PutMapping("/groups/{code}")
    @PreAuthorize("hasAuthority('" + SystemPermissions.Role.GROUP_META_UPDATE + "')")
    public Result<PermissionGroupResponse> updateGroupMeta(
            @PathVariable String code, @Valid @RequestBody UpdatePermissionGroupMetaRequest request) {
        return Result.ok(permissionCatalogService.updateGroupMeta(code, request));
    }
}
