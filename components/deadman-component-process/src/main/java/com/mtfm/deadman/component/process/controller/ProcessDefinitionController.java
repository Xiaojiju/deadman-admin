package com.mtfm.deadman.component.process.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mtfm.deadman.common.page.PageParam;
import com.mtfm.deadman.common.page.PageResponse;
import com.mtfm.deadman.common.result.Result;
import com.mtfm.deadman.component.process.service.ProcessDefinitionService;
import com.mtfm.deadman.component.process.models.response.FlowDefPublishLogResponse;
import com.mtfm.deadman.extension.workflow.dsl.WorkflowDsl;
import com.mtfm.deadman.extension.workflow.models.response.FlowDefinitionDetailResponse;
import com.mtfm.deadman.extension.workflow.models.response.FlowDefinitionSummaryResponse;
import com.mtfm.deadman.security.LoginUser;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * 流程定义 API（管理端产品面：草稿 / 发布 / 审计）。
 */
@RestController
@RequestMapping("/api/process/definitions")
@RequiredArgsConstructor
public class ProcessDefinitionController {

    private final ProcessDefinitionService processDefinitionService;

    /**
     * 创建流程草稿。
     *
     * @param dsl 画布 DSL
     * @return 定义详情
     */
    @PostMapping
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).DEFINITION_WRITE)")
    public Result<FlowDefinitionDetailResponse> create(@Valid @RequestBody WorkflowDsl dsl) {
        return Result.ok(processDefinitionService.createDraft(dsl));
    }

    /**
     * 更新流程草稿。
     *
     * @param id  定义 ID
     * @param dsl 画布 DSL
     * @return 定义详情
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).DEFINITION_WRITE)")
    public Result<FlowDefinitionDetailResponse> update(@PathVariable Long id, @Valid @RequestBody WorkflowDsl dsl) {
        return Result.ok(processDefinitionService.updateDraft(id, dsl));
    }

    /**
     * 流程定义详情。
     *
     * @param id 定义 ID
     * @return 详情
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).DEFINITION_READ)")
    public Result<FlowDefinitionDetailResponse> detail(@PathVariable Long id) {
        return Result.ok(processDefinitionService.getDetail(id));
    }

    /**
     * 流程定义分页列表。
     *
     * @param query   分页参数
     * @param status  状态筛选（可逗号分隔：DRAFT / PUBLISHED / DEPRECATED）
     * @param keyword 标题、定义键或分类关键词
     * @return 分页结果
     */
    @GetMapping
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).DEFINITION_READ)")
    public Result<PageResponse<FlowDefinitionSummaryResponse>> page(
            @Valid PageParam query,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword) {
        return Result.ok(processDefinitionService.page(query, status, keyword));
    }

    /**
     * 发布流程定义。
     *
     * @param id        定义 ID
     * @param loginUser 当前用户
     * @return 发布后详情
     */
    @PostMapping("/{id}/publish")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).DEFINITION_PUBLISH)")
    public Result<FlowDefinitionDetailResponse> publish(
            @PathVariable Long id, @AuthenticationPrincipal LoginUser loginUser) {
        return Result.ok(processDefinitionService.publish(id, loginUser.getUserId()));
    }

    /**
     * 按定义键查询发布语义变更审计。
     *
     * @param defKey 定义键
     * @param query  分页
     * @return 审计分页
     */
    @GetMapping("/publish-logs")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).DEFINITION_READ)")
    public Result<PageResponse<FlowDefPublishLogResponse>> publishLogs(
            @RequestParam String defKey, @Valid PageParam query) {
        return Result.ok(processDefinitionService.pagePublishLogs(defKey, query));
    }
}
