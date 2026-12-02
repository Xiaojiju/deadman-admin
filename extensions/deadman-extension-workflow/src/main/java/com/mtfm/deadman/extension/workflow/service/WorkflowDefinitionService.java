package com.mtfm.deadman.extension.workflow.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.entity.FlowDefEdge;
import com.mtfm.deadman.extension.workflow.entity.FlowDefNode;
import com.mtfm.deadman.extension.workflow.entity.FlowDefinition;
import com.mtfm.deadman.extension.workflow.mapper.FlowDefEdgeMapper;
import com.mtfm.deadman.extension.workflow.mapper.FlowDefNodeMapper;
import com.mtfm.deadman.extension.workflow.mapper.FlowDefinitionMapper;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;

import lombok.RequiredArgsConstructor;

/**
 * 流程定义运行时读服务：已发布拓扑与 START 节点。
 * <p>草稿/发布/审计由组件 {@code ProcessDefinitionService} 承接。
 */
@Service
@RequiredArgsConstructor
public class WorkflowDefinitionService {

    private final FlowDefinitionMapper flowDefinitionMapper;
    private final FlowDefNodeMapper flowDefNodeMapper;
    private final FlowDefEdgeMapper flowDefEdgeMapper;

    /**
     * 按主键加载定义（供运行时组装 VO / 归档）。
     *
     * @param id 定义 ID
     * @return 定义实体
     */
    public FlowDefinition requireDefinitionPublic(Long id) {
        FlowDefinition entity = flowDefinitionMapper.selectById(id);
        if (entity == null) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_DEFINITION_NOT_FOUND,
                    "result.WORKFLOW_DEFINITION_NOT_FOUND",
                    "流程定义不存在");
        }
        return entity;
    }

    /**
     * 按定义键查找当前已发布版本。
     *
     * @param defKey 定义键
     * @return 已发布定义
     */
    public FlowDefinition requirePublishedByKey(String defKey) {
        FlowDefinition published = flowDefinitionMapper.selectOne(new LambdaQueryWrapper<FlowDefinition>()
                .eq(FlowDefinition::getDefKey, defKey)
                .eq(FlowDefinition::getStatus, WorkflowStatuses.DEF_PUBLISHED)
                .orderByDesc(FlowDefinition::getVersion)
                .last("LIMIT 1"));
        if (published == null) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_NO_PUBLISHED_VERSION,
                    "result.WORKFLOW_NO_PUBLISHED_VERSION",
                    "流程尚未发布，无法发起");
        }
        return published;
    }

    /**
     * 加载定义下全部节点。
     *
     * @param definitionId 定义 ID
     * @return 节点列表
     */
    public List<FlowDefNode> listNodes(Long definitionId) {
        return flowDefNodeMapper.selectList(new LambdaQueryWrapper<FlowDefNode>()
                .eq(FlowDefNode::getDefinitionId, definitionId)
                .orderByAsc(FlowDefNode::getSortOrder)
                .orderByAsc(FlowDefNode::getId));
    }

    /**
     * 取定义的 START 节点。
     *
     * @param definitionId 定义 ID
     * @return START 节点
     */
    public FlowDefNode requireStartNode(Long definitionId) {
        return listNodes(definitionId).stream()
                .filter(n -> WorkflowStatuses.NODE_START.equals(n.getNodeType()))
                .findFirst()
                .orElseThrow(() -> new BusinessException(
                        WorkflowErrorCodes.WORKFLOW_TOPOLOGY_INVALID,
                        "result.WORKFLOW_TOPOLOGY_INVALID",
                        "流程拓扑异常：缺少 START 节点",
                        "缺少 START 节点"));
    }

    /**
     * 加载定义下全部边。
     *
     * @param definitionId 定义 ID
     * @return 边列表
     */
    public List<FlowDefEdge> listEdges(Long definitionId) {
        return flowDefEdgeMapper.selectList(new LambdaQueryWrapper<FlowDefEdge>()
                .eq(FlowDefEdge::getDefinitionId, definitionId)
                .orderByAsc(FlowDefEdge::getSortOrder)
                .orderByAsc(FlowDefEdge::getId));
    }
}
