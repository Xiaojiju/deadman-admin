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
import com.mtfm.deadman.component.process.models.response.ProcessTaskMineStatsResponse;
import com.mtfm.deadman.extension.workflow.models.request.AddSignTaskRequest;
import com.mtfm.deadman.extension.workflow.models.request.CcTaskRequest;
import com.mtfm.deadman.extension.workflow.models.request.CompleteTaskRequest;
import com.mtfm.deadman.extension.workflow.models.request.TransferTaskRequest;
import com.mtfm.deadman.extension.workflow.service.WorkflowRuntimeService;
import com.mtfm.deadman.extension.workflow.models.response.FlowInstanceDetailResponse;
import com.mtfm.deadman.extension.workflow.models.response.FlowTaskResponse;
import com.mtfm.deadman.security.LoginUser;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * 流程任务 API（管理端产品面）。
 */
@RestController
@RequestMapping("/api/process/tasks")
@RequiredArgsConstructor
public class ProcessTaskController {

    private final WorkflowRuntimeService workflowRuntimeService;

    /**
     * 我的任务列表。
     *
     * @param status    状态筛选（可空）
     * @param kind      任务种类 APPROVE/CC（可空，默认 APPROVE）
     * @param query     分页
     * @param loginUser 当前用户
     * @return 任务分页
     */
    @GetMapping("/mine")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).TASK_HANDLE)")
    public Result<PageResponse<FlowTaskResponse>> mine(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String kind,
            @Valid PageParam query,
            @AuthenticationPrincipal LoginUser loginUser) {
        return Result.ok(workflowRuntimeService.pageMyTasks(loginUser.getUserId(), status, kind, query));
    }

    /**
     * 我的待办统计（仅计数，不拉任务明细）。
     *
     * @param loginUser 当前用户
     * @return 待办统计
     */
    @GetMapping("/mine/stats")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).TASK_HANDLE)")
    public Result<ProcessTaskMineStatsResponse> mineStats(@AuthenticationPrincipal LoginUser loginUser) {
        long pending = workflowRuntimeService.countMyTasks(loginUser.getUserId(), "PENDING", null);
        return Result.ok(new ProcessTaskMineStatsResponse(pending, 0L));
    }

    /**
     * 办理任务（同意/驳回）。
     *
     * @param id        任务 ID
     * @param request   决策
     * @param loginUser 当前用户
     * @return 实例详情
     */
    @PostMapping("/{id}/complete")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).TASK_HANDLE)")
    public Result<FlowInstanceDetailResponse> complete(
            @PathVariable Long id,
            @Valid @RequestBody CompleteTaskRequest request,
            @AuthenticationPrincipal LoginUser loginUser) {
        return Result.ok(workflowRuntimeService.completeTask(id, request, loginUser.getUserId()));
    }

    /**
     * 转办任务（当前办理人将待办交给他人，不推进节点）。
     *
     * @param id        任务 ID
     * @param request   目标办理人与说明
     * @param loginUser 当前用户
     * @return 实例详情
     */
    @PostMapping("/{id}/transfer")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).TASK_HANDLE)")
    public Result<FlowInstanceDetailResponse> transfer(
            @PathVariable Long id,
            @Valid @RequestBody TransferTaskRequest request,
            @AuthenticationPrincipal LoginUser loginUser) {
        return Result.ok(workflowRuntimeService.transferTask(id, request, loginUser.getUserId()));
    }

    /**
     * 抄送：当前办理人将知会发给指定用户（不推进节点）。
     *
     * @param id        源审批任务 ID
     * @param request   被抄送人
     * @param loginUser 当前用户
     * @return 实例详情
     */
    @PostMapping("/{id}/cc")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).TASK_HANDLE)")
    public Result<FlowInstanceDetailResponse> cc(
            @PathVariable Long id,
            @Valid @RequestBody CcTaskRequest request,
            @AuthenticationPrincipal LoginUser loginUser) {
        return Result.ok(workflowRuntimeService.ccTask(id, request, loginUser.getUserId()));
    }

    /**
     * 抄送已阅。
     *
     * @param id        抄送任务 ID
     * @param loginUser 当前用户
     * @return 更新后的任务
     */
    @PostMapping("/{id}/read")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).TASK_HANDLE)")
    public Result<FlowTaskResponse> read(
            @PathVariable Long id, @AuthenticationPrincipal LoginUser loginUser) {
        return Result.ok(workflowRuntimeService.readCcTask(id, loginUser.getUserId()));
    }

    /**
     * 后加签：同节点插入审批待办，当前办理人保持 PENDING，不推进节点。
     *
     * @param id        源审批任务 ID
     * @param request   加签人
     * @param loginUser 当前用户
     * @return 实例详情
     */
    @PostMapping("/{id}/add-sign")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.component.process.permission.ProcessPermissions).TASK_HANDLE)")
    public Result<FlowInstanceDetailResponse> addSign(
            @PathVariable Long id,
            @Valid @RequestBody AddSignTaskRequest request,
            @AuthenticationPrincipal LoginUser loginUser) {
        return Result.ok(workflowRuntimeService.addSignTask(id, request, loginUser.getUserId()));
    }
}
