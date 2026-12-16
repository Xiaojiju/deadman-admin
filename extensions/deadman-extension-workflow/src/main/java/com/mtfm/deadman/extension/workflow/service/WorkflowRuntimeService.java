package com.mtfm.deadman.extension.workflow.service;

import java.time.LocalDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mtfm.deadman.common.page.PageParam;
import com.mtfm.deadman.common.page.PageResponse;
import com.mtfm.deadman.extension.workflow.action.ReadCcTaskAction;
import com.mtfm.deadman.extension.workflow.models.request.AddSignTaskRequest;
import com.mtfm.deadman.extension.workflow.models.request.CcTaskRequest;
import com.mtfm.deadman.extension.workflow.models.request.CompleteTaskRequest;
import com.mtfm.deadman.extension.workflow.models.request.SkipOutboxRequest;
import com.mtfm.deadman.extension.workflow.models.request.StartInstanceRequest;
import com.mtfm.deadman.extension.workflow.models.request.TransferTaskRequest;
import com.mtfm.deadman.extension.workflow.entity.FlowDefNode;
import com.mtfm.deadman.extension.workflow.entity.FlowDefinition;
import com.mtfm.deadman.extension.workflow.entity.FlowInstance;
import com.mtfm.deadman.extension.workflow.entity.FlowOutbox;
import com.mtfm.deadman.extension.workflow.mapper.FlowInstanceMapper;
import com.mtfm.deadman.extension.workflow.runtime.BizNoGenerator;
import com.mtfm.deadman.extension.workflow.runtime.FlowTokenService;
import com.mtfm.deadman.extension.workflow.runtime.FlowVarService;
import com.mtfm.deadman.extension.workflow.runtime.WorkflowAdvanceEngine;
import com.mtfm.deadman.extension.workflow.runtime.WorkflowInstanceRuntime;
import com.mtfm.deadman.extension.workflow.runtime.WorkflowOutboxService;
import com.mtfm.deadman.extension.workflow.spi.ExecutionScope;
import com.mtfm.deadman.extension.workflow.spi.TaskAction;
import com.mtfm.deadman.extension.workflow.spi.TaskActionContext;
import com.mtfm.deadman.extension.workflow.spi.TaskActionRegistry;
import com.mtfm.deadman.extension.workflow.spi.TaskActionResult;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;
import com.mtfm.deadman.extension.workflow.models.response.FlowInstanceDetailResponse;
import com.mtfm.deadman.extension.workflow.models.response.FlowInstanceSummaryResponse;
import com.mtfm.deadman.extension.workflow.models.response.FlowOutboxResponse;
import com.mtfm.deadman.extension.workflow.models.response.FlowTaskResponse;

import lombok.RequiredArgsConstructor;

/**
 * 流程运行时门面：发起、办结、出站运维与任务动作；推进内核见 {@link WorkflowAdvanceEngine}。
 */
@Service
@RequiredArgsConstructor
public class WorkflowRuntimeService {

    private final WorkflowDefinitionService definitionService;
    private final WorkflowQueryService workflowQueryService;
    private final WorkflowAdvanceEngine advanceEngine;
    private final WorkflowInstanceRuntime instanceRuntime;
    private final FlowInstanceMapper flowInstanceMapper;
    private final FlowTokenService flowTokenService;
    private final FlowVarService flowVarService;
    private final WorkflowOutboxService workflowOutboxService;
    private final BizNoGenerator bizNoGenerator;
    private final TaskActionRegistry taskActionRegistry;

    /**
     * 按已发布定义键发起实例。
     *
     * @param request       发起请求
     * @param starterUserId 发起人
     * @return 实例详情
     */
    @Transactional(rollbackFor = Exception.class)
    public FlowInstanceDetailResponse start(StartInstanceRequest request, Long starterUserId) {
        FlowDefinition definition = definitionService.requirePublishedByKey(request.defKey());
        FlowDefNode start = definitionService.requireStartNode(definition.getId());
        LocalDateTime now = LocalDateTime.now();
        FlowInstance instance = FlowInstance.builder()
                .definitionId(definition.getId())
                .defKey(definition.getDefKey())
                .defVersion(definition.getVersion())
                .bizNo(bizNoGenerator.next())
                .status(WorkflowStatuses.INSTANCE_RUNNING)
                .starterUserId(starterUserId)
                .currentNodeCode(start.getNodeCode())
                .formJson(request.formJson())
                .startedAt(now)
                .build();
        flowInstanceMapper.insert(instance);
        flowVarService.seedForm(instance.getId(), request.formJson());
        ExecutionScope scope = flowTokenService.createRoot(instance.getId(), start.getNodeCode());
        Long instanceId = advanceEngine.enter(instance, start.getNodeCode(), scope);
        return workflowQueryService.getInstanceDetail(instanceId);
    }

    /**
     * 办理待办任务。
     *
     * @param taskId     任务 ID
     * @param request    决策
     * @param operatorId 操作人
     * @return 实例详情
     */
    @Transactional(rollbackFor = Exception.class)
    public FlowInstanceDetailResponse completeTask(Long taskId, CompleteTaskRequest request, Long operatorId) {
        Long instanceId = advanceEngine.completeTask(taskId, request, operatorId);
        return workflowQueryService.getInstanceDetail(instanceId);
    }

    /**
     * 出站成功：CAS SUCCEEDED + 唤醒（同事务）。
     *
     * @param outboxId     出站 ID
     * @param instanceId   实例
     * @param nodeCode     节点
     * @param responseBody 响应
     * @return 详情
     */
    @Transactional(rollbackFor = Exception.class)
    public FlowInstanceDetailResponse completeOutboxAndResume(
            Long outboxId, Long instanceId, String nodeCode, String responseBody) {
        FlowOutbox outbox = workflowOutboxService.requireOutbox(outboxId);
        if (!workflowOutboxService.markSucceededIfRunning(outboxId, responseBody)) {
            return workflowQueryService.getInstanceDetail(instanceId);
        }
        Long advanced = advanceEngine.resumeAfterService(
                instanceId, nodeCode, responseBody, outbox.getTokenKey(), true);
        return workflowQueryService.getInstanceDetail(advanced);
    }

    /**
     * SERVICE 唤醒推进。
     *
     * @param instanceId   实例
     * @param nodeCode     节点
     * @param responseBody 响应
     * @param tokenKey     出站绑定令牌（可空）
     * @return 详情
     */
    @Transactional(rollbackFor = Exception.class)
    public FlowInstanceDetailResponse resumeAfterService(
            Long instanceId, String nodeCode, String responseBody, String tokenKey) {
        Long advanced = advanceEngine.resumeAfterService(instanceId, nodeCode, responseBody, tokenKey, true);
        return workflowQueryService.getInstanceDetail(advanced);
    }

    /**
     * 转办。
     *
     * @param taskId     任务
     * @param request    请求
     * @param operatorId 操作人
     * @return 详情
     */
    @Transactional(rollbackFor = Exception.class)
    public FlowInstanceDetailResponse transferTask(Long taskId, TransferTaskRequest request, Long operatorId) {
        TaskAction action = taskActionRegistry.of(WorkflowStatuses.TASK_ACTION_TRANSFER);
        TaskActionResult result = action.execute(new TaskActionContext(taskId, operatorId, request));
        return workflowQueryService.getInstanceDetail(requireInstanceId(result));
    }

    /**
     * 抄送。
     *
     * @param taskId     任务
     * @param request    请求
     * @param operatorId 操作人
     * @return 详情
     */
    @Transactional(rollbackFor = Exception.class)
    public FlowInstanceDetailResponse ccTask(Long taskId, CcTaskRequest request, Long operatorId) {
        TaskAction action = taskActionRegistry.of(WorkflowStatuses.TASK_ACTION_CC);
        TaskActionResult result = action.execute(new TaskActionContext(taskId, operatorId, request));
        return workflowQueryService.getInstanceDetail(requireInstanceId(result));
    }

    /**
     * 抄送已阅。
     *
     * @param taskId     任务
     * @param operatorId 操作人
     * @return 任务 VO
     */
    @Transactional(rollbackFor = Exception.class)
    public FlowTaskResponse readCcTask(Long taskId, Long operatorId) {
        TaskAction action = taskActionRegistry.of(ReadCcTaskAction.ACTION);
        TaskActionResult result = action.execute(new TaskActionContext(taskId, operatorId, null));
        if (result instanceof TaskActionResult.TaskView view) {
            return view.task();
        }
        throw new IllegalStateException("抄送已阅动作须返回 TaskView");
    }

    /**
     * 加签。
     *
     * @param taskId     任务
     * @param request    请求
     * @param operatorId 操作人
     * @return 详情
     */
    @Transactional(rollbackFor = Exception.class)
    public FlowInstanceDetailResponse addSignTask(Long taskId, AddSignTaskRequest request, Long operatorId) {
        TaskAction action = taskActionRegistry.of(WorkflowStatuses.TASK_ACTION_ADD_SIGN);
        TaskActionResult result = action.execute(new TaskActionContext(taskId, operatorId, request));
        return workflowQueryService.getInstanceDetail(requireInstanceId(result));
    }

    private static Long requireInstanceId(TaskActionResult result) {
        if (result instanceof TaskActionResult.InstanceId id) {
            return id.instanceId();
        }
        throw new IllegalStateException("任务动作须返回 InstanceId");
    }

    /**
     * 实例详情（委托读模型）。
     *
     * @param instanceId 实例
     * @return 详情
     */
    public FlowInstanceDetailResponse getInstanceDetail(Long instanceId) {
        return workflowQueryService.getInstanceDetail(instanceId);
    }

    /**
     * 实例分页（委托读模型）。
     *
     * @param query         分页
     * @param status        状态
     * @param starterUserId 发起人
     * @param keyword       关键字
     * @return 分页
     */
    public PageResponse<FlowInstanceSummaryResponse> pageInstances(
            PageParam query, String status, Long starterUserId, String keyword) {
        return workflowQueryService.pageInstances(query, status, starterUserId, keyword);
    }

    /**
     * 我的任务（委托读模型）。
     *
     * @param userId 用户
     * @param status 状态
     * @param kind   种类
     * @param query  分页
     * @return 分页
     */
    public PageResponse<FlowTaskResponse> pageMyTasks(Long userId, String status, String kind, PageParam query) {
        return workflowQueryService.pageMyTasks(userId, status, kind, query);
    }

    /**
     * 统计当前用户任务数量。
     *
     * @param userId 用户 ID
     * @param status 状态
     * @param kind   种类
     * @return 数量
     */
    public long countMyTasks(Long userId, String status, String kind) {
        return workflowQueryService.countMyTasks(userId, status, kind);
    }

    /**
     * 出站分页（运维）。
     *
     * @param status     状态
     * @param instanceId 实例
     * @param query      分页
     * @return 分页
     */
    public PageResponse<FlowOutboxResponse> pageOutbox(String status, Long instanceId, PageParam query) {
        return workflowOutboxService.page(status, instanceId, query);
    }

    /**
     * 失败出站重投。
     *
     * @param outboxId 出站 ID
     * @return 出站 VO
     */
    @Transactional(rollbackFor = Exception.class)
    public FlowOutboxResponse retryOutbox(Long outboxId) {
        return workflowOutboxService.toResponse(workflowOutboxService.requeueFailed(outboxId));
    }

    /**
     * 跳过出站并推进（审计留痕）。
     *
     * @param outboxId   出站 ID
     * @param request    原因
     * @param operatorId 操作人
     * @return 实例详情
     */
    @Transactional(rollbackFor = Exception.class)
    public FlowInstanceDetailResponse skipOutbox(Long outboxId, SkipOutboxRequest request, Long operatorId) {
        FlowOutbox probe = workflowOutboxService.requireOutbox(outboxId);
        FlowInstance instance = instanceRuntime.requireForUpdate(probe.getInstanceId());
        FlowDefNode node = definitionService.listNodes(instance.getDefinitionId()).stream()
                .filter(n -> probe.getNodeCode().equals(n.getNodeCode()))
                .findFirst()
                .orElse(null);
        String nodeName = node == null ? probe.getNodeCode() : node.getNodeName();
        FlowOutbox outbox =
                workflowOutboxService.skipWithAudit(outboxId, operatorId, request.reason(), nodeName);
        Long advanced = advanceEngine.resumeAfterService(
                outbox.getInstanceId(),
                outbox.getNodeCode(),
                outbox.getResponseBody() == null ? "{}" : outbox.getResponseBody(),
                outbox.getTokenKey(),
                false);
        return workflowQueryService.getInstanceDetail(advanced);
    }
}
