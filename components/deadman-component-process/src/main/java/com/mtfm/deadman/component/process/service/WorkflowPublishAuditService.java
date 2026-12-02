package com.mtfm.deadman.component.process.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mtfm.deadman.common.page.PageParam;
import com.mtfm.deadman.common.page.PageResponse;
import com.mtfm.deadman.extension.workflow.entity.FlowDefEdge;
import com.mtfm.deadman.extension.workflow.entity.FlowDefNode;
import com.mtfm.deadman.component.process.entity.FlowDefPublishLog;
import com.mtfm.deadman.extension.workflow.entity.FlowDefinition;
import com.mtfm.deadman.component.process.mapper.FlowDefPublishLogMapper;
import com.mtfm.deadman.component.process.publish.FlowDefPublishDiff;
import com.mtfm.deadman.component.process.publish.FlowDefSemanticChange;
import com.mtfm.deadman.component.process.models.response.FlowDefPublishLogResponse;

import lombok.RequiredArgsConstructor;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * 流程发布语义变更审计（组件高级能力）。
 */
@Service
@RequiredArgsConstructor
public class WorkflowPublishAuditService {

    private final FlowDefPublishLogMapper publishLogMapper;
    private final JsonMapper jsonMapper;

    /**
     * 对比并写入发布审计；无变更时仍落一条空变更（便于追踪发布动作）。
     *
     * @param previousDef   上一已发布定义（可空）
     * @param previousNodes 上一节点
     * @param previousEdges 上一边
     * @param nextDef       新发布定义
     * @param nextNodes     新节点
     * @param nextEdges     新边
     * @param actorUserId   操作人（可空）
     */
    public void recordPublish(
            FlowDefinition previousDef,
            List<FlowDefNode> previousNodes,
            List<FlowDefEdge> previousEdges,
            FlowDefinition nextDef,
            List<FlowDefNode> nextNodes,
            List<FlowDefEdge> nextEdges,
            Long actorUserId) {
        List<FlowDefSemanticChange> changes = FlowDefPublishDiff.diff(
                previousDef, previousNodes, previousEdges, nextDef, nextNodes, nextEdges);
        FlowDefPublishLog log = FlowDefPublishLog.builder()
                .defKey(nextDef.getDefKey())
                .definitionId(nextDef.getId())
                .fromVersion(previousDef == null || previousDef.getVersion() == null
                        ? 0
                        : previousDef.getVersion())
                .toVersion(nextDef.getVersion())
                .actorUserId(actorUserId)
                .changesJson(toJson(changes))
                .build();
        publishLogMapper.insert(log);
    }

    /**
     * 按定义键分页查询发布审计。
     *
     * @param defKey 定义键
     * @param query  分页
     * @return 分页结果
     */
    public PageResponse<FlowDefPublishLogResponse> pageByDefKey(String defKey, PageParam query) {
        if (!StringUtils.hasText(defKey)) {
            return PageResponse.of(List.of(), 0, query);
        }
        Page<FlowDefPublishLog> page = publishLogMapper.selectPage(
                new Page<>(query.resolvedCurrent(), query.resolvedSize()),
                new LambdaQueryWrapper<FlowDefPublishLog>()
                        .eq(FlowDefPublishLog::getDefKey, defKey.trim())
                        .orderByDesc(FlowDefPublishLog::getToVersion)
                        .orderByDesc(FlowDefPublishLog::getId));
        List<FlowDefPublishLogResponse> records = page.getRecords().stream().map(this::toVo).toList();
        return PageResponse.of(records, page.getTotal(), query);
    }

    private FlowDefPublishLogResponse toVo(FlowDefPublishLog log) {
        return new FlowDefPublishLogResponse(
                log.getId(),
                log.getDefKey(),
                log.getDefinitionId(),
                log.getFromVersion(),
                log.getToVersion(),
                log.getActorUserId(),
                fromJson(log.getChangesJson()),
                log.getCreateTime());
    }

    private String toJson(List<FlowDefSemanticChange> changes) {
        try {
            return jsonMapper.writeValueAsString(changes);
        } catch (JacksonException ex) {
            throw new IllegalStateException("发布审计序列化失败", ex);
        }
    }

    private List<FlowDefSemanticChange> fromJson(String json) {
        if (!StringUtils.hasText(json)) {
            return List.of();
        }
        try {
            return jsonMapper.readValue(json, new TypeReference<List<FlowDefSemanticChange>>() {
            });
        } catch (JacksonException ex) {
            throw new IllegalStateException("发布审计反序列化失败", ex);
        }
    }
}
