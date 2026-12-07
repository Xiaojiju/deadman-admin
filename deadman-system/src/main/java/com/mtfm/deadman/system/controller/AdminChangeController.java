package com.mtfm.deadman.system.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mtfm.deadman.common.page.PageResponse;
import com.mtfm.deadman.common.result.Result;
import com.mtfm.deadman.system.models.params.audit.AdminChangePageQuery;
import com.mtfm.deadman.system.models.response.audit.AdminChangeResponse;
import com.mtfm.deadman.system.service.AdminChangeLog;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * 管理端统一变更审计查询。
 */
@RestController
@RequestMapping("/api/admin-changes")
@RequiredArgsConstructor
public class AdminChangeController {

    private final AdminChangeLog changeLog;

    /**
     * 分页查询管理端变更审计。
     *
     * @param query 分页与筛选
     * @return 分页结果
     */
    @GetMapping
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.system.permission.SystemPermissions.Audit).LIST_READ)")
    public Result<PageResponse<AdminChangeResponse>> page(@Valid AdminChangePageQuery query) {
        return Result.ok(changeLog.page(query));
    }
}
