package com.mtfm.deadman.extension.workflow.runtime;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.entity.FlowToken;
import com.mtfm.deadman.extension.workflow.mapper.FlowTokenMapper;
import com.mtfm.deadman.extension.workflow.spi.ExecutionScope;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;

import lombok.RequiredArgsConstructor;

/**
 * 执行令牌：创建、移动、分叉、汇合判定与取消。
 */
@Service
@RequiredArgsConstructor
public class FlowTokenService {

    private final FlowTokenMapper flowTokenMapper;

    /**
     * 发起根令牌（ACTIVE @ start）。
     *
     * @param instanceId 实例
     * @param startCode  START 节点
     * @return scope
     */
    public ExecutionScope createRoot(Long instanceId, String startCode) {
        FlowToken token = insert(instanceId, startCode, WorkflowStatuses.TOKEN_ACTIVE, null, null);
        ExecutionScope scope = new ExecutionScope();
        scope.setActiveTokenKey(token.getTokenKey());
        return scope;
    }

    /**
     * 将 ACTIVE 令牌落到下一节点（直通推进）。
     *
     * @param instanceId 实例
     * @param scope      作用域
     * @param nodeCode   目标节点
     */
    public void arrive(Long instanceId, ExecutionScope scope, String nodeCode) {
        FlowToken token = requireActive(instanceId, scope);
        token.setNodeCode(nodeCode);
        flowTokenMapper.updateById(token);
    }

    /**
     * 停靠等待：ACTIVE → WAIT。
     *
     * @param instanceId 实例
     * @param scope      作用域
     */
    public void markWait(Long instanceId, ExecutionScope scope) {
        FlowToken token = requireActive(instanceId, scope);
        token.setStatus(WorkflowStatuses.TOKEN_WAIT);
        flowTokenMapper.updateById(token);
        scope.setActiveTokenKey(null);
    }

    /**
     * 消费当前 ACTIVE（终态）。
     *
     * @param instanceId 实例
     * @param scope      作用域
     */
    public void consumeActive(Long instanceId, ExecutionScope scope) {
        if (!StringUtils.hasText(scope.getActiveTokenKey())) {
            return;
        }
        FlowToken token = requireByKey(instanceId, scope.getActiveTokenKey());
        token.setStatus(WorkflowStatuses.TOKEN_CONSUMED);
        flowTokenMapper.updateById(token);
        scope.setActiveTokenKey(null);
    }

    /**
     * 分叉：消费父 ACTIVE，为各分支创建 WAIT 子令牌。
     *
     * @param instanceId  实例
     * @param scope       作用域
     * @param branchCodes 分支节点
     * @param joinCode    汇合 JOIN
     */
    public void fork(Long instanceId, ExecutionScope scope, List<String> branchCodes, String joinCode) {
        FlowToken parent = requireActive(instanceId, scope);
        parent.setStatus(WorkflowStatuses.TOKEN_CONSUMED);
        flowTokenMapper.updateById(parent);
        for (String branch : branchCodes) {
            insert(instanceId, branch, WorkflowStatuses.TOKEN_WAIT, parent.getTokenKey(), joinCode);
        }
        scope.setActiveTokenKey(null);
    }

    /**
     * 审批节点办结：按节点消费 WAIT（该节点通常仅一条）。
     *
     * @param instanceId 实例
     * @param nodeCode   办结节点
     * @return 汇合结果
     */
    public JoinRelease releaseWaitAtNode(Long instanceId, String nodeCode) {
        return releaseWaitAtNode(instanceId, nodeCode, null);
    }

    /**
     * 办结 WAIT：可选按 {@code tokenKey} 精确消费（出站唤醒防串扰）。
     *
     * @param instanceId 实例
     * @param nodeCode   办结节点
     * @param tokenKey   出站绑定的令牌键；空则按节点取一条 WAIT
     * @return 汇合结果
     */
    public JoinRelease releaseWaitAtNode(Long instanceId, String nodeCode, String tokenKey) {
        FlowToken wait;
        int consumed;
        if (StringUtils.hasText(tokenKey)) {
            wait = flowTokenMapper.selectOne(new LambdaQueryWrapper<FlowToken>()
                    .eq(FlowToken::getInstanceId, instanceId)
                    .eq(FlowToken::getNodeCode, nodeCode)
                    .eq(FlowToken::getTokenKey, tokenKey)
                    .eq(FlowToken::getStatus, WorkflowStatuses.TOKEN_WAIT)
                    .last("LIMIT 1"));
            if (wait == null) {
                throw tokenMissing(nodeCode);
            }
            consumed = flowTokenMapper.consumeWaitByKey(instanceId, nodeCode, tokenKey);
        } else {
            wait = flowTokenMapper.selectOne(new LambdaQueryWrapper<FlowToken>()
                    .eq(FlowToken::getInstanceId, instanceId)
                    .eq(FlowToken::getNodeCode, nodeCode)
                    .eq(FlowToken::getStatus, WorkflowStatuses.TOKEN_WAIT)
                    .last("LIMIT 1"));
            if (wait == null) {
                throw tokenMissing(nodeCode);
            }
            consumed = flowTokenMapper.consumeWaitById(wait.getId());
        }
        if (consumed == 0) {
            throw tokenMissing(nodeCode);
        }

        if (!StringUtils.hasText(wait.getParentTokenKey())) {
            // 串行：重生 ACTIVE 于当前节点，供 advanceFrom 继续出边
            ExecutionScope scope = new ExecutionScope();
            FlowToken active = insert(instanceId, nodeCode, WorkflowStatuses.TOKEN_ACTIVE, null, null);
            scope.setActiveTokenKey(active.getTokenKey());
            return new JoinRelease(false, null, null, scope);
        }

        long openSiblings = flowTokenMapper.selectCount(new LambdaQueryWrapper<FlowToken>()
                .eq(FlowToken::getInstanceId, instanceId)
                .eq(FlowToken::getParentTokenKey, wait.getParentTokenKey())
                .in(FlowToken::getStatus, WorkflowStatuses.TOKEN_WAIT, WorkflowStatuses.TOKEN_ACTIVE));
        FlowToken parent = requireByKey(instanceId, wait.getParentTokenKey());
        String forkNode = parent.getNodeCode();
        if (openSiblings > 0) {
            return new JoinRelease(true, wait.getJoinNode(), forkNode, new ExecutionScope());
        }
        // 汇齐：在 JOIN 放置 ACTIVE
        ExecutionScope scope = new ExecutionScope();
        FlowToken joinToken = insert(
                instanceId, wait.getJoinNode(), WorkflowStatuses.TOKEN_ACTIVE, null, null);
        scope.setActiveTokenKey(joinToken.getTokenKey());
        return new JoinRelease(false, wait.getJoinNode(), forkNode, scope);
    }

    /**
     * 取消实例上所有未终态令牌。
     *
     * @param instanceId 实例
     */
    public void cancelOpen(Long instanceId) {
        List<FlowToken> open = flowTokenMapper.selectList(new LambdaQueryWrapper<FlowToken>()
                .eq(FlowToken::getInstanceId, instanceId)
                .in(FlowToken::getStatus, WorkflowStatuses.TOKEN_ACTIVE, WorkflowStatuses.TOKEN_WAIT));
        for (FlowToken token : open) {
            token.setStatus(WorkflowStatuses.TOKEN_CANCELLED);
            flowTokenMapper.updateById(token);
        }
    }

    /**
     * 退回重提：消费当前节点 WAIT，取消其余开放令牌，在目标节点放置新 ACTIVE。
     *
     * @param instanceId 实例
     * @param fromNode   驳回所在节点
     * @param toNode     退回目标
     * @return 含 ACTIVE 的执行域
     */
    public ExecutionScope relocateAfterReject(Long instanceId, String fromNode, String toNode) {
        FlowToken wait = flowTokenMapper.selectOne(new LambdaQueryWrapper<FlowToken>()
                .eq(FlowToken::getInstanceId, instanceId)
                .eq(FlowToken::getNodeCode, fromNode)
                .eq(FlowToken::getStatus, WorkflowStatuses.TOKEN_WAIT)
                .last("LIMIT 1"));
        if (wait == null) {
            throw tokenMissing(fromNode);
        }
        int consumed = flowTokenMapper.consumeWaitById(wait.getId());
        if (consumed == 0) {
            throw tokenMissing(fromNode);
        }
        cancelOpen(instanceId);
        FlowToken active = insert(instanceId, toNode, WorkflowStatuses.TOKEN_ACTIVE, null, null);
        ExecutionScope scope = new ExecutionScope();
        scope.setActiveTokenKey(active.getTokenKey());
        return scope;
    }

    private FlowToken insert(
            Long instanceId, String nodeCode, String status, String parentKey, String joinNode) {
        FlowToken token = FlowToken.builder()
                .instanceId(instanceId)
                .tokenKey(UUID.randomUUID().toString().replace("-", ""))
                .nodeCode(nodeCode)
                .status(status)
                .parentTokenKey(parentKey)
                .joinNode(joinNode)
                .build();
        flowTokenMapper.insert(token);
        return token;
    }

    private FlowToken requireActive(Long instanceId, ExecutionScope scope) {
        if (!StringUtils.hasText(scope.getActiveTokenKey())) {
            throw topology("缺少 ACTIVE 令牌");
        }
        FlowToken token = requireByKey(instanceId, scope.getActiveTokenKey());
        if (!WorkflowStatuses.TOKEN_ACTIVE.equals(token.getStatus())) {
            throw topology("令牌非 ACTIVE: " + token.getTokenKey());
        }
        return token;
    }

    private FlowToken requireByKey(Long instanceId, String tokenKey) {
        FlowToken token = flowTokenMapper.selectOne(new LambdaQueryWrapper<FlowToken>()
                .eq(FlowToken::getInstanceId, instanceId)
                .eq(FlowToken::getTokenKey, tokenKey)
                .last("LIMIT 1"));
        if (token == null) {
            throw topology("令牌不存在: " + tokenKey);
        }
        return token;
    }

    private static BusinessException tokenMissing(String nodeCode) {
        return new BusinessException(
                WorkflowErrorCodes.WORKFLOW_TOKEN_MISSING,
                "result.WORKFLOW_TOKEN_MISSING",
                "流程令牌缺失或已消费：" + nodeCode,
                nodeCode);
    }

    private static BusinessException topology(String detail) {
        return new BusinessException(
                WorkflowErrorCodes.WORKFLOW_TOPOLOGY_INVALID,
                "result.WORKFLOW_TOPOLOGY_INVALID",
                "流程拓扑异常：" + detail,
                detail);
    }

    /**
     * 办结 WAIT 后的汇合判定结果。
     *
     * @param waitingSiblings 仍有兄弟未办结
     * @param joinNode        汇合节点（有父令牌时）
     * @param forkNode        分叉节点编码（展示用，来自父令牌）
     * @param scope           可继续推进的 scope（含 ACTIVE）
     */
    public record JoinRelease(
            boolean waitingSiblings, String joinNode, String forkNode, ExecutionScope scope) {
    }
}
