package com.mtfm.deadman.component.process.controller;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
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
import com.mtfm.deadman.component.process.models.request.DeprecateDefinitionRequest;
import com.mtfm.deadman.component.process.models.request.SaveFormSchemaRequest;
import com.mtfm.deadman.component.process.models.response.DeprecateDefinitionResponse;
import com.mtfm.deadman.component.process.models.response.DeprecationPreviewResponse;
import com.mtfm.deadman.component.process.models.response.FlowDefinitionAssigneeCatalogResponse;
import com.mtfm.deadman.component.process.models.response.ProcessDefinitionStatsResponse;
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
     * @param defKey  精确匹配定义键
     * @return 分页结果
     */
    @GetMapping
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).DEFINITION_READ)")
    public Result<PageResponse<FlowDefinitionSummaryResponse>> page(
            @Valid PageParam query,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String defKey) {
        return Result.ok(processDefinitionService.page(query, status, keyword, defKey));
    }

    /**
     * 按状态全量列表（无分页）。
     *
     * @param status 状态，支持逗号分隔（如 {@code PUBLISHED}）
     * @return 摘要列表
     */
    @GetMapping("/list")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).DEFINITION_READ)")
    public Result<List<FlowDefinitionSummaryResponse>> listByStatus(@RequestParam String status) {
        return Result.ok(processDefinitionService.listByStatus(status));
    }

    /**
     * 列表页顶部统计（定义状态计数 + 在途实例汇总）。
     *
     * @return 统计结果
     */
    @GetMapping("/stats")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).DEFINITION_READ)")
    public Result<ProcessDefinitionStatsResponse> stats() {
        return Result.ok(processDefinitionService.stats());
    }

    /**
     * 定义审批人目录：扫描 DSL 中 USER / ROLE 引用并补全展示信息。
     *
     * @param id 定义 ID
     * @return 审批人用户与角色摘要
     */
    @GetMapping("/{id}/assignee-catalog")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).DEFINITION_READ)")
    public Result<FlowDefinitionAssigneeCatalogResponse> assigneeCatalog(@PathVariable Long id) {
        return Result.ok(processDefinitionService.assigneeCatalog(id));
    }

    /**
     * 按定义键列出全部版本（含更新时间，供切换/发布选择）。
     *
     * @param defKey 定义键
     * @return 版本列表
     */
    @GetMapping("/versions")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).DEFINITION_READ)")
    public Result<List<FlowDefinitionSummaryResponse>> versions(@RequestParam String defKey) {
        return Result.ok(processDefinitionService.listVersions(defKey));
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
     * 下线预览：该版本当前运行中的实例数。
     *
     * @param id 定义 ID
     * @return 运行中实例数
     */
    @GetMapping("/{id}/deprecation")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).DEFINITION_READ)")
    public Result<DeprecationPreviewResponse> deprecationPreview(@PathVariable Long id) {
        return Result.ok(processDefinitionService.previewDeprecation(id));
    }

    /**
     * 下线已发布流程定义。
     *
     * @param id      定义 ID
     * @param request 在途处理策略
     * @return 下线结果
     */
    @PostMapping("/{id}/deprecate")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).DEFINITION_PUBLISH)")
    public Result<DeprecateDefinitionResponse> deprecate(
            @PathVariable Long id, @Valid @RequestBody DeprecateDefinitionRequest request) {
        return Result.ok(processDefinitionService.deprecate(id, request.strategy()));
    }

    /**
     * 基于已有版本复制为新草稿。
     *
     * @param id 源定义 ID
     * @return 新草稿
     */
    @PostMapping("/{id}/fork-draft")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).DEFINITION_WRITE)")
    public Result<FlowDefinitionDetailResponse> forkDraft(@PathVariable Long id) {
        return Result.ok(processDefinitionService.forkDraft(id));
    }

    /**
     * 保存表单编排 Schema 并关联到流程定义。
     *
     * @param id      定义 ID
     * @param request Schema 请求
     * @return 更新后详情
     */
    @PutMapping("/{id}/form-schema")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).DEFINITION_WRITE)")
    public Result<FlowDefinitionDetailResponse> saveFormSchema(
            @PathVariable Long id, @Valid @RequestBody SaveFormSchemaRequest request) {
        return Result.ok(processDefinitionService.saveFormSchema(id, request.formSchemaJson()));
    }

    /**
     * 删除流程定义。已产生流程实例的版本拒绝删除。
     *
     * @param id 定义 ID
     * @return 空结果
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).DEFINITION_WRITE)")
    public Result<Void> delete(@PathVariable Long id) {
        processDefinitionService.delete(id);
        return Result.ok();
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
