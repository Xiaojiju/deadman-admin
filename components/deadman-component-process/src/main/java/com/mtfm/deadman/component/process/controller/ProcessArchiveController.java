package com.mtfm.deadman.component.process.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mtfm.deadman.common.page.PageParam;
import com.mtfm.deadman.common.page.PageResponse;
import com.mtfm.deadman.common.result.Result;
import com.mtfm.deadman.component.process.service.WorkflowArchiveService;
import com.mtfm.deadman.component.process.models.response.FlowArchiveDetailResponse;
import com.mtfm.deadman.component.process.models.response.FlowArchiveSummaryResponse;
import com.mtfm.deadman.security.LoginUser;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * 流程归档 API（只读快照 + 存量补档）。
 */
@RestController
@RequestMapping("/api/process/archives")
@RequiredArgsConstructor
public class ProcessArchiveController {

    private final WorkflowArchiveService workflowArchiveService;

    /**
     * 归档分页列表。
     *
     * @param query     分页
     * @param status    终态筛选
     * @param mine      仅当前用户发起
     * @param keyword   关键词
     * @param loginUser 当前用户
     * @return 分页结果
     */
    @GetMapping
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).ARCHIVE_READ)")
    public Result<PageResponse<FlowArchiveSummaryResponse>> page(
            @Valid PageParam query,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Boolean mine,
            @RequestParam(required = false) String keyword,
            @AuthenticationPrincipal LoginUser loginUser) {
        Long starterUserId = Boolean.TRUE.equals(mine) ? loginUser.getUserId() : null;
        return Result.ok(workflowArchiveService.pageArchives(query, status, starterUserId, keyword));
    }

    /**
     * 归档详情。
     *
     * @param id 归档 ID
     * @return 详情
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).ARCHIVE_READ)")
    public Result<FlowArchiveDetailResponse> detail(@PathVariable Long id) {
        return Result.ok(workflowArchiveService.getById(id));
    }

    /**
     * 按实例 ID 查归档。
     *
     * @param instanceId 实例 ID
     * @return 详情
     */
    @GetMapping("/by-instance/{instanceId}")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).ARCHIVE_READ)")
    public Result<FlowArchiveDetailResponse> byInstance(@PathVariable Long instanceId) {
        return Result.ok(workflowArchiveService.getByInstanceId(instanceId));
    }

    /**
     * 存量终态实例补档（幂等）。
     *
     * @param instanceId 实例 ID
     * @return 归档详情
     */
    @PostMapping("/rebuild/{instanceId}")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).ARCHIVE_WRITE)")
    public Result<FlowArchiveDetailResponse> rebuild(@PathVariable Long instanceId) {
        return Result.ok(workflowArchiveService.rebuild(instanceId));
    }
}
