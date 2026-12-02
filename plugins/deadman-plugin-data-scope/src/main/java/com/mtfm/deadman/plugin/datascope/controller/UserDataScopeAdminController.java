package com.mtfm.deadman.plugin.datascope.controller;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mtfm.deadman.common.result.Result;
import com.mtfm.deadman.common.spi.DataScopeUserBridge;
import com.mtfm.deadman.plugin.datascope.models.request.AssignUserDataScopeRequest;
import com.mtfm.deadman.plugin.datascope.model.DataScopeProfile;
import com.mtfm.deadman.plugin.datascope.service.DataScopeSessionCache;
import com.mtfm.deadman.plugin.datascope.service.UserDataScopeProfileService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * 用户数据权限独立管理接口（与角色解耦）。
 */
@RestController
@RequestMapping("/api/users/{userId}/data-scope")
@RequiredArgsConstructor
public class UserDataScopeAdminController {

    private final UserDataScopeProfileService profileService;
    private final DataScopeSessionCache sessionCache;
    private final DataScopeUserBridge userBridge;

    /**
     * 查询用户数据范围配置。
     *
     * @param userId 用户 ID
     * @return 数据权限配置
     */
    @GetMapping
    @PreAuthorize("hasAuthority('user:list:read')")
    public Result<DataScopeResponse> getDataScope(@PathVariable Long userId) {
        userBridge.requireExists(userId);
        return Result.ok(toResponse(userId, profileService.resolveProfile(userId)));
    }

    /**
     * 分配用户数据范围（覆盖式），并刷新运行时缓存。
     *
     * @param userId  用户 ID
     * @param request 数据范围请求
     * @return 更新后的数据权限配置
     */
    @PutMapping
    @PreAuthorize("hasAuthority('user:update')")
    public Result<DataScopeResponse> assignDataScope(
            @PathVariable Long userId, @Valid @RequestBody AssignUserDataScopeRequest request) {
        userBridge.requireExists(userId);
        profileService.assignScope(userId, request.scopeType(), request.customDeptIds());
        sessionCache.refresh(userId);
        return Result.ok(toResponse(userId, profileService.resolveProfile(userId)));
    }

    private DataScopeResponse toResponse(Long userId, DataScopeProfile profile) {
        return new DataScopeResponse(
                userId,
                profile.scopeType().name(),
                profile.customDeptIds().stream().sorted().toList());
    }

    /**
     * 用户数据权限配置视图。
     *
     * @param userId        用户 ID
     * @param scopeType     数据范围类型
     * @param customDeptIds CUSTOM 可见部门 ID 列表
     */
    public record DataScopeResponse(Long userId, String scopeType, List<Long> customDeptIds) {
    }
}
