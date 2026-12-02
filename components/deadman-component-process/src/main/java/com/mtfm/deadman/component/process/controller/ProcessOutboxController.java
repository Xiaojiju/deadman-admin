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
import com.mtfm.deadman.extension.workflow.models.request.SkipOutboxRequest;
import com.mtfm.deadman.extension.workflow.service.WorkflowRuntimeService;
import com.mtfm.deadman.extension.workflow.models.response.FlowInstanceDetailResponse;
import com.mtfm.deadman.extension.workflow.models.response.FlowOutboxResponse;
import com.mtfm.deadman.security.LoginUser;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * 流程出站运维 API。
 */
@RestController
@RequestMapping("/api/process/outbox")
@RequiredArgsConstructor
public class ProcessOutboxController {

    private final WorkflowRuntimeService workflowRuntimeService;

    /**
     * 出站分页列表。
     *
     * @param query      分页
     * @param status     状态（如 FAILED）
     * @param instanceId 实例 ID（可空）
     * @return 出站分页
     */
    @GetMapping
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).OUTBOX_READ)")
    public Result<PageResponse<FlowOutboxResponse>> page(
            @Valid PageParam query,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long instanceId) {
        return Result.ok(workflowRuntimeService.pageOutbox(status, instanceId, query));
    }

    /**
     * 失败出站一键重投。
     *
     * @param id 出站 ID
     * @return 更新后的出站
     */
    @PostMapping("/{id}/retry")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).OUTBOX_OPERATE)")
    public Result<FlowOutboxResponse> retry(@PathVariable Long id) {
        return Result.ok(workflowRuntimeService.retryOutbox(id));
    }

    /**
     * 跳过出站并推进实例（须填原因）。
     *
     * @param id        出站 ID
     * @param request   跳过原因
     * @param loginUser 当前用户
     * @return 实例详情
     */
    @PostMapping("/{id}/skip")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).OUTBOX_OPERATE)")
    public Result<FlowInstanceDetailResponse> skip(
            @PathVariable Long id,
            @Valid @RequestBody SkipOutboxRequest request,
            @AuthenticationPrincipal LoginUser loginUser) {
        return Result.ok(workflowRuntimeService.skipOutbox(id, request, loginUser.getUserId()));
    }
}
