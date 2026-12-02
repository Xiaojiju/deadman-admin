package com.mtfm.deadman.system.controller;

import com.mtfm.deadman.common.result.Result;
import com.mtfm.deadman.common.page.PageParam;
import com.mtfm.deadman.common.page.PageResponse;
import com.mtfm.deadman.system.entity.SysAdminChange;
import com.mtfm.deadman.system.service.AdminChangeLog;
import com.mtfm.deadman.system.models.request.org.AssignDepartmentUsersRequest;
import com.mtfm.deadman.system.models.request.org.CreateDepartmentRequest;
import com.mtfm.deadman.system.domain.department.DepartmentOperations;
import com.mtfm.deadman.system.models.request.org.UpdateDepartmentRequest;
import com.mtfm.deadman.system.service.DepartmentAdminService;
import com.mtfm.deadman.system.models.response.org.DepartmentTreeResponse;
import com.mtfm.deadman.system.models.response.org.DepartmentResponse;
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
 * 组织部门管理接口。
 */
@RestController
@RequestMapping("/api/departments")
@RequiredArgsConstructor
public class DepartmentController {

    private final DepartmentAdminService departmentAdminService;
    private final AdminChangeLog changeLog;

    @GetMapping("/transfers")
    @PreAuthorize("hasAuthority('dept:list:read')")
    public Result<PageResponse<SysAdminChange>> transfers(@Valid PageParam query) {
        return Result.ok(changeLog.page("department", query));
    }
    private final DepartmentOperations departmentOperations;

    /**
     * 部门扁平列表
     *
     * @return 按排序号、编码升序的部门列表
     */
    @GetMapping
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.system.permission.SystemPermissions.Org).DEPT_LIST_READ)")
    public Result<List<DepartmentResponse>> list() {
        return Result.ok(departmentAdminService.listDepartments());
    }

    /**
     * 部门树
     *
     * @return 根部门及其下级嵌套树
     */
    @GetMapping("/tree")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.system.permission.SystemPermissions.Org).DEPT_LIST_READ)")
    public Result<List<DepartmentTreeResponse>> tree() {
        return Result.ok(departmentAdminService.listDepartmentTree());
    }

    /**
     * 部门详情
     *
     * @param departmentId 部门 ID
     * @return 部门详情
     */
    @GetMapping("/{departmentId}")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.system.permission.SystemPermissions.Org).DEPT_LIST_READ)")
    public Result<DepartmentResponse> detail(@PathVariable Long departmentId) {
        return Result.ok(departmentAdminService.getDepartment(departmentId));
    }

    /**
     * 创建部门
     *
     * @param request 创建部门请求
     * @return 新建部门详情
     */
    @PostMapping
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.system.permission.SystemPermissions.Org).DEPT_CREATE)")
    public Result<DepartmentResponse> create(@Valid @RequestBody CreateDepartmentRequest request) {
        return Result.ok(departmentAdminService.createDepartment(request));
    }

    /**
     * 更新部门
     *
     * @param departmentId 部门 ID
     * @param request      更新部门请求（null 字段表示不修改）
     * @return 更新后的部门详情
     */
    @PutMapping("/{departmentId}")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.system.permission.SystemPermissions.Org).DEPT_UPDATE)")
    public Result<DepartmentResponse> update(
            @PathVariable Long departmentId, @Valid @RequestBody UpdateDepartmentRequest request) {
        return Result.ok(departmentAdminService.updateDepartment(departmentId, request));
    }

    /**
     * 删除部门
     *
     * @param departmentId 部门 ID
     * @return 空响应
     */
    @DeleteMapping("/{departmentId}")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.system.permission.SystemPermissions.Org).DEPT_DELETE)")
    public Result<Void> delete(@PathVariable Long departmentId) {
        departmentAdminService.deleteDepartment(departmentId);
        return Result.ok();
    }

    /**
     * 覆盖式绑定部门成员。
     *
     * @param departmentId 部门 ID
     * @param request      用户 ID 列表
     * @return 空响应
     */
    @GetMapping("/{departmentId}/members")
    @PreAuthorize("hasAuthority('dept:list:read')")
    public Result<List<DepartmentOperations.Member>> listMembers(@PathVariable Long departmentId) {
        return Result.ok(departmentOperations.listMembers(departmentId));
    }

    @PutMapping("/{departmentId}/members")
    @PreAuthorize("hasAuthority('dept:update')")
    public Result<Void> replaceMembers(@PathVariable Long departmentId, @Valid @RequestBody GroupMembersRequest request) {
        departmentOperations.replaceGroupMembers(departmentId, request.members().stream()
                .map(item -> new DepartmentOperations.Member(item.userId(), item.tag(), null)).toList());
        return Result.ok();
    }

    public record GroupMembersRequest(
            @jakarta.validation.constraints.NotNull List<@Valid MemberRequest> members) {
    }

    public record MemberRequest(
            @jakarta.validation.constraints.NotNull Long userId,
            @jakarta.validation.constraints.Size(max = 32) String tag) {
    }

    @GetMapping("/{departmentId}/users")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.system.permission.SystemPermissions.Org).DEPT_LIST_READ)")
    public Result<List<Long>> listUsers(@PathVariable Long departmentId) {
        return Result.ok(departmentOperations.findUserIdsByDepartment(departmentId));
    }

    @PutMapping("/{departmentId}/users")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.system.permission.SystemPermissions.Org).DEPT_UPDATE)")
    public Result<Void> assignUsers(
            @PathVariable Long departmentId, @Valid @RequestBody AssignDepartmentUsersRequest request) {
        departmentOperations.replaceDepartmentUsers(departmentId, request.userIds());
        return Result.ok();
    }
}
