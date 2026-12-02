package com.mtfm.deadman.extension.workflow.runtime;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.models.request.CompleteTaskRequest;
import com.mtfm.deadman.extension.workflow.entity.FlowDefEdge;
import com.mtfm.deadman.extension.workflow.entity.FlowDefNode;
import com.mtfm.deadman.extension.workflow.entity.FlowInstance;
import com.mtfm.deadman.extension.workflow.entity.FlowTask;
import com.mtfm.deadman.extension.workflow.service.WorkflowDefinitionService;
import com.mtfm.deadman.extension.workflow.spi.ExecutionScope;
import com.mtfm.deadman.extension.workflow.spi.NodeContext;
import com.mtfm.deadman.extension.workflow.spi.NodeHandlerRegistry;
import com.mtfm.deadman.extension.workflow.spi.NodeOutcome;
import com.mtfm.deadman.extension.workflow.spi.TaskOutcome;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;

import lombok.RequiredArgsConstructor;

/**
 * 流程推进内核：只负责编排与输送上下文；实例态经 {@link WorkflowInstanceRuntime}。
 * <p>返回实例 ID，读模型由门面组装；归档等高级能力订阅终态事件。
 */
@Component
@RequiredArgsConstructor
public class WorkflowAdvanceEngine {

    private final WorkflowDefinitionService definitionService;
    private final WorkflowInstanceRuntime instanceRuntime;
    private final NodeHandlerRegistry nodeHandlerRegistry;
    private final ServiceNodeConfigParser serviceNodeConfigParser;
    private final EdgeRouter edgeRouter;
    private final BranchActivationSupport branchActivationSupport;
    private final WorkflowEventPublisher eventPublisher;

    /**
     * 从指定节点进入并推进。
     *
     * @param instance 实例
     * @param nodeCode 节点
     * @param scope    令牌域
     * @return 实例 ID
     */
    public Long enter(FlowInstance instance, String nodeCode, ExecutionScope scope) {
        Topology topology = loadTopology(instance.getDefinitionId());
        return enterNode(instance, nodeCode, topology, LocalDateTime.now(), scope, new HashSet<>());
    }

    /**
     * 办理审批任务并按 TaskOutcome 推进。
     *
     * @param taskId     任务
     * @param request    决策
     * @param operatorId 办理人
     * @return 实例 ID
     */
    public Long completeTask(Long taskId, CompleteTaskRequest request, Long operatorId) {
        String decision = request.decision() == null ? "" : request.decision().trim().toUpperCase();
        FlowTask probe = instanceRuntime.findTask(taskId);
        if (probe == null) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_TASK_NOT_FOUND,
                    "result.WORKFLOW_TASK_NOT_FOUND",
                    "流程任务不存在");
        }
        FlowInstance instance = instanceRuntime.requireForUpdate(probe.getInstanceId());
        LocalDateTime now = LocalDateTime.now();
        FlowTask task = instanceRuntime.completeApproveTaskCas(
                taskId, operatorId, decision, request.comment(), now);
        eventPublisher.taskCompleted(instance, task);

        Topology topology = loadTopology(instance.getDefinitionId());
        FlowDefNode currentNode = topology.nodeMap().get(task.getNodeCode());
        Map<String, Object> vars = instanceRuntime.conditionVars(instance);
        TaskOutcome outcome = nodeHandlerRegistry
                .of(currentNode.getNodeType())
                .onTaskCompleted(
                        new NodeContext(
                                instance,
                                currentNode,
                                topology.nodeMap(),
                                topology.edges(),
                                now,
                                new ExecutionScope(),
                                vars,
                                request.rejectToNode()),
                        task);

        if (outcome instanceof TaskOutcome.WaitMore) {
            instanceRuntime.parkAt(instance, task.getNodeCode());
            return instance.getId();
        }
        if (outcome instanceof TaskOutcome.Abort) {
            instanceRuntime.tokenCancelOpen(instance);
            instanceRuntime.cancelOpenOutbox(instance, "实例驳回作废出站");
            instanceRuntime.markRejected(instance, now);
            fireEnded(instance);
            return instance.getId();
        }
        if (outcome instanceof TaskOutcome.RejectToNode rejectTo) {
            instanceRuntime.cancelOpenOutbox(instance, "退回重提作废出站");
            ExecutionScope relocated = instanceRuntime.tokenRelocateAfterReject(
                    instance, task.getNodeCode(), rejectTo.targetNode());
            return enterNode(instance, rejectTo.targetNode(), topology, now, relocated, new HashSet<>());
        }
        if (!(outcome instanceof TaskOutcome.Release release)) {
            throw topology("未知 TaskOutcome");
        }

        FlowTokenService.JoinRelease joinRelease =
                instanceRuntime.tokenReleaseWait(instance, release.fromNode(), null);
        if (joinRelease.waitingSiblings()) {
            instanceRuntime.parkJoinHint(instance, release.fromNode(), joinRelease);
            return instance.getId();
        }
        if (StringUtils.hasText(joinRelease.joinNode())) {
            return enterNode(
                    instance, joinRelease.joinNode(), topology, now, joinRelease.scope(), new HashSet<>());
        }
        return leaveNode(instance, release.fromNode(), topology, now, joinRelease.scope());
    }

    /**
     * SERVICE 唤醒推进（调用方已保证同事务）。
     *
     * @param instanceId         实例
     * @param nodeCode           节点
     * @param responseBody       响应
     * @param tokenKey           出站绑定令牌；空则按节点消费 WAIT
     * @param applyOutputMapping true 时按 outputAs/outputPath 写 INSTANCE 变量；skip 路径传 false
     * @return 实例 ID
     */
    public Long resumeAfterService(
            Long instanceId,
            String nodeCode,
            String responseBody,
            String tokenKey,
            boolean applyOutputMapping) {
        FlowInstance instance = instanceRuntime.requireForUpdate(instanceId);
        if (!WorkflowStatuses.INSTANCE_RUNNING.equals(instance.getStatus())) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_INSTANCE_NOT_RUNNING,
                    "result.WORKFLOW_INSTANCE_NOT_RUNNING",
                    "流程实例非运行中，无法唤醒服务节点");
        }
        Topology topology = loadTopology(instance.getDefinitionId());
        FlowDefNode serviceNode = topology.nodeMap().get(nodeCode);
        if (serviceNode == null || !WorkflowStatuses.NODE_SERVICE.equals(serviceNode.getNodeType())) {
            throw topology("仅 SERVICE 节点可被出站唤醒: " + nodeCode);
        }
        String outputAs = null;
        String outputPath = null;
        if (applyOutputMapping && StringUtils.hasText(serviceNode.getConfigJson())) {
            try {
                ServiceNodeConfig config =
                        serviceNodeConfigParser.parseForRuntime(serviceNode.getConfigJson(), nodeCode);
                outputAs = config.outputAs();
                outputPath = config.outputPath();
            } catch (BusinessException ignored) {
                // 配置异常时仅落原始响应
            }
        }
        instanceRuntime.writeServiceResponse(instance, nodeCode, responseBody, outputAs, outputPath);
        LocalDateTime now = LocalDateTime.now();
        FlowTokenService.JoinRelease release =
                instanceRuntime.tokenReleaseWait(instance, nodeCode, tokenKey);
        if (release.waitingSiblings()) {
            instanceRuntime.parkJoinHint(instance, nodeCode, release);
            return instance.getId();
        }
        if (StringUtils.hasText(release.joinNode())) {
            return enterNode(instance, release.joinNode(), topology, now, release.scope(), new HashSet<>());
        }
        return leaveNode(instance, nodeCode, topology, now, release.scope());
    }

    private Topology loadTopology(Long definitionId) {
        List<FlowDefNode> nodes = definitionService.listNodes(definitionId);
        List<FlowDefEdge> edges = definitionService.listEdges(definitionId);
        Map<String, FlowDefNode> nodeMap = nodes.stream()
                .collect(Collectors.toMap(FlowDefNode::getNodeCode, Function.identity(), (a, b) -> a));
        return new Topology(nodeMap, edges);
    }

    private Long leaveNode(
            FlowInstance instance,
            String fromNodeCode,
            Topology topology,
            LocalDateTime now,
            ExecutionScope scope) {
        List<String> targets = edgeRouter.requireSingle(fromNodeCode, topology.edges());
        return enterNode(instance, targets.getFirst(), topology, now, scope, new HashSet<>());
    }

    private Long enterNode(
            FlowInstance instance,
            String nodeCode,
            Topology topology,
            LocalDateTime now,
            ExecutionScope scope,
            Set<String> visitedContinue) {
        FlowDefNode node = topology.nodeMap().get(nodeCode);
        if (node == null) {
            throw topology("节点不存在: " + nodeCode);
        }
        instance.setCurrentNodeCode(nodeCode);
        if (StringUtils.hasText(scope.getActiveTokenKey())) {
            instanceRuntime.tokenArrive(instance, scope, nodeCode);
        }
        Map<String, Object> vars = instanceRuntime.conditionVars(instance);
        NodeOutcome outcome = nodeHandlerRegistry
                .of(node.getNodeType())
                .execute(new NodeContext(
                        instance, node, topology.nodeMap(), topology.edges(), now, scope, vars));

        if (outcome instanceof NodeOutcome.Continue cont) {
            List<String> targets = cont.targets();
            if (targets.size() == 1) {
                String next = targets.getFirst();
                if (!visitedContinue.add(nodeCode + "->" + next)) {
                    throw topology("推进出现环: " + next);
                }
                return enterNode(instance, next, topology, now, scope, visitedContinue);
            }
            String join = edgeRouter.requireJoinOfBranches(targets, topology.edges(), topology.nodeMap());
            instanceRuntime.tokenFork(instance, scope, targets, join);
            branchActivationSupport.activate(instance, targets, topology.nodeMap());
            instanceRuntime.save(instance);
            return instance.getId();
        }
        if (outcome instanceof NodeOutcome.Complete) {
            instanceRuntime.tokenConsumeActive(instance, scope);
            instanceRuntime.markCompleted(instance, now);
            fireEnded(instance);
            return instance.getId();
        }
        instanceRuntime.save(instance);
        if (StringUtils.hasText(scope.getActiveTokenKey())) {
            instanceRuntime.tokenMarkWait(instance, scope);
        }
        return instance.getId();
    }

    private void fireEnded(FlowInstance instance) {
        eventPublisher.instanceEnded(instance);
    }

    private static BusinessException topology(String detail) {
        return new BusinessException(
                WorkflowErrorCodes.WORKFLOW_TOPOLOGY_INVALID,
                "result.WORKFLOW_TOPOLOGY_INVALID",
                "流程拓扑异常：" + detail,
                detail);
    }

    /**
     * 已发布定义拓扑只读视图。
     *
     * @param nodeMap 节点表
     * @param edges   边表
     */
    private record Topology(Map<String, FlowDefNode> nodeMap, List<FlowDefEdge> edges) {
    }
}
