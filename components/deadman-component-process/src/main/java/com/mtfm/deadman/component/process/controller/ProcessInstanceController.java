package com.mtfm.deadman.component.process.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mtfm.deadman.common.page.PageParam;
import com.mtfm.deadman.common.page.PageResponse;
import com.mtfm.deadman.common.result.Result;
import com.mtfm.deadman.component.process.service.ProcessStartScopeGuard;
import com.mtfm.deadman.extension.workflow.models.request.StartInstanceRequest;
import com.mtfm.deadman.extension.workflow.service.WorkflowRuntimeService;
import com.mtfm.deadman.extension.workflow.models.response.FlowInstanceDetailResponse;
import com.mtfm.deadman.extension.workflow.models.response.FlowInstanceSummaryResponse;
import com.mtfm.deadman.security.LoginUser;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * 流程实例 API（管理端产品面）。
 */
@RestController
@RequestMapping("/api/process/instances")
@RequiredArgsConstructor
public class ProcessInstanceController {

    private final WorkflowRuntimeService workflowRuntimeService;
    private final ProcessStartScopeGuard processStartScopeGuard;

    /**
     * 发起流程实例。
     *
     * @param request   发起请求
     * @param loginUser 当前用户
     * @return 实例详情
     */
    @PostMapping
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).INSTANCE_START)")
    public Result<FlowInstanceDetailResponse> start(
            @Valid @RequestBody StartInstanceRequest request, @AuthenticationPrincipal LoginUser loginUser) {
        processStartScopeGuard.assertAllowed(request.defKey(), loginUser.getUserId());
        return Result.ok(workflowRuntimeService.start(request, loginUser.getUserId()));
    }

    /**
     * 流程实例分页列表。
     *
     * @param query     分页
     * @param status    状态（可逗号分隔）
     * @param mine      为 true 时仅当前用户发起的实例
     * @param keyword   关键词
     * @param loginUser 当前用户
     * @return 实例摘要分页
     */
    @GetMapping
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).INSTANCE_READ)")
    public Result<PageResponse<FlowInstanceSummaryResponse>> page(
            @Valid PageParam query,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Boolean mine,
            @RequestParam(required = false) String keyword,
            @AuthenticationPrincipal LoginUser loginUser) {
        Long starterUserId = Boolean.TRUE.equals(mine) ? loginUser.getUserId() : null;
        return Result.ok(workflowRuntimeService.pageInstances(query, status, starterUserId, keyword));
    }

    /**
     * 流程实例详情。
     *
     * @param id 实例 ID
     * @return 详情
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).INSTANCE_READ)")
    public Result<FlowInstanceDetailResponse> detail(@PathVariable Long id) {
        return Result.ok(workflowRuntimeService.getInstanceDetail(id));
    }
}
