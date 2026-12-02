package com.mtfm.deadman.component.process.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.common.page.PageParam;
import com.mtfm.deadman.common.page.PageResponse;
import com.mtfm.deadman.component.process.models.response.FlowDefPublishLogResponse;
import com.mtfm.deadman.extension.workflow.dsl.WorkflowDsl;
import com.mtfm.deadman.extension.workflow.dsl.WorkflowDslConverter;
import com.mtfm.deadman.extension.workflow.entity.FlowDefEdge;
import com.mtfm.deadman.extension.workflow.entity.FlowDefNode;
import com.mtfm.deadman.extension.workflow.entity.FlowDefinition;
import com.mtfm.deadman.extension.workflow.mapper.FlowDefEdgeMapper;
import com.mtfm.deadman.extension.workflow.mapper.FlowDefNodeMapper;
import com.mtfm.deadman.extension.workflow.mapper.FlowDefinitionMapper;
import com.mtfm.deadman.extension.workflow.service.WorkflowDefinitionService;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;
import com.mtfm.deadman.extension.workflow.models.response.FlowDefinitionDetailResponse;
import com.mtfm.deadman.extension.workflow.models.response.FlowDefinitionSummaryResponse;

import lombok.RequiredArgsConstructor;

/**
 * 流程定义管理（组件高级能力）：草稿、发布、发布审计与定义查询。
 * <p>引擎 {@link WorkflowDefinitionService} 仅保留运行时读拓扑。
 */
@Service
@RequiredArgsConstructor
public class ProcessDefinitionService {

    private final FlowDefinitionMapper flowDefinitionMapper;
    private final FlowDefNodeMapper flowDefNodeMapper;
    private final FlowDefEdgeMapper flowDefEdgeMapper;
    private final WorkflowDslConverter dslConverter;
    private final WorkflowPublishAuditService publishAuditService;
    private final WorkflowDefinitionService workflowDefinitionService;

    /**
     * 创建草稿。
     *
     * @param dsl 画布 DSL
     * @return 定义详情
     */
    @Transactional(rollbackFor = Exception.class)
    public FlowDefinitionDetailResponse createDraft(WorkflowDsl dsl) {
        WorkflowDsl normalized = dslConverter.normalize(dsl);
        String defKey = StringUtils.hasText(normalized.meta().defKey())
                ? normalized.meta().defKey().trim()
                : "wf_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        ensureNoDraft(defKey);
        FlowDefinition entity = FlowDefinition.builder()
                .defKey(defKey)
                .version(0)
                .status(WorkflowStatuses.DEF_DRAFT)
                .title(normalized.meta().title())
                .category(normalized.meta().category())
                .urgency(normalized.meta().urgency())
                .dslJson(dslConverter.toJson(withDefKey(normalized, defKey)))
                .build();
        flowDefinitionMapper.insert(entity);
        return toDetail(entity);
    }

    /**
     * 更新草稿 DSL。
     *
     * @param id  定义 ID
     * @param dsl 新 DSL
     * @return 更新后详情
     */
    @Transactional(rollbackFor = Exception.class)
    public FlowDefinitionDetailResponse updateDraft(Long id, WorkflowDsl dsl) {
        FlowDefinition entity = requireDefinition(id);
        if (!WorkflowStatuses.DEF_DRAFT.equals(entity.getStatus())) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_DEFINITION_NOT_DRAFT,
                    "result.WORKFLOW_DEFINITION_NOT_DRAFT",
                    "仅草稿状态的流程定义可编辑");
        }
        WorkflowDsl normalized = dslConverter.normalize(dsl);
        WorkflowDsl keyed = withDefKey(normalized, entity.getDefKey());
        entity.setTitle(keyed.meta().title());
        entity.setCategory(keyed.meta().category());
        entity.setUrgency(keyed.meta().urgency());
        entity.setDslJson(dslConverter.toJson(keyed));
        flowDefinitionMapper.updateById(entity);
        return toDetail(entity);
    }

    /**
     * 发布草稿：写入结构化 node/edge，升版本并记录语义审计。
     *
     * @param id          定义 ID
     * @param actorUserId 操作人（可空）
     * @return 发布后详情
     */
    @Transactional(rollbackFor = Exception.class)
    public FlowDefinitionDetailResponse publish(Long id, Long actorUserId) {
        FlowDefinition entity = requireDefinition(id);
        if (!WorkflowStatuses.DEF_DRAFT.equals(entity.getStatus())) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_DEFINITION_NOT_DRAFT,
                    "result.WORKFLOW_DEFINITION_NOT_DRAFT",
                    "仅草稿状态的流程定义可编辑");
        }
        FlowDefinition previous = findCurrentPublished(entity.getDefKey());
        List<FlowDefNode> previousNodes =
                previous == null ? List.of() : workflowDefinitionService.listNodes(previous.getId());
        List<FlowDefEdge> previousEdges =
                previous == null ? List.of() : workflowDefinitionService.listEdges(previous.getId());

        WorkflowDsl dsl = dslConverter.fromJson(entity.getDslJson());
        WorkflowDslConverter.ConvertedGraph graph = dslConverter.toStructured(dsl, entity.getId());
        replaceStructuredGraph(entity.getId(), graph);

        int nextVersion = nextPublishedVersion(entity.getDefKey());
        deprecatePublished(entity.getDefKey());

        entity.setVersion(nextVersion);
        entity.setStatus(WorkflowStatuses.DEF_PUBLISHED);
        entity.setPublishedAt(LocalDateTime.now());
        flowDefinitionMapper.updateById(entity);

        List<FlowDefNode> nextNodes = workflowDefinitionService.listNodes(entity.getId());
        List<FlowDefEdge> nextEdges = workflowDefinitionService.listEdges(entity.getId());
        publishAuditService.recordPublish(
                previous, previousNodes, previousEdges, entity, nextNodes, nextEdges, actorUserId);
        return toDetail(entity);
    }

    /**
     * 发布草稿（无操作人）。
     *
     * @param id 定义 ID
     * @return 发布后详情
     */
    @Transactional(rollbackFor = Exception.class)
    public FlowDefinitionDetailResponse publish(Long id) {
        return publish(id, null);
    }

    /**
     * 按定义键分页查询发布审计。
     *
     * @param defKey 定义键
     * @param query  分页
     * @return 审计分页
     */
    public PageResponse<FlowDefPublishLogResponse> pagePublishLogs(String defKey, PageParam query) {
        return publishAuditService.pageByDefKey(defKey, query);
    }

    /**
     * 定义详情。
     *
     * @param id 定义 ID
     * @return 详情
     */
    public FlowDefinitionDetailResponse getDetail(Long id) {
        return toDetail(requireDefinition(id));
    }

    /**
     * 分页列表。
     *
     * @param query 分页参数
     * @return 分页结果
     */
    public PageResponse<FlowDefinitionSummaryResponse> page(PageParam query) {
        return page(query, null, null);
    }

    /**
     * 分页列表（可按状态、关键词筛选）。
     *
     * @param query   分页参数
     * @param status  状态，支持逗号分隔（如 {@code DRAFT,PUBLISHED}）
     * @param keyword 标题 / 定义键 / 分类模糊匹配
     * @return 分页结果
     */
    public PageResponse<FlowDefinitionSummaryResponse> page(PageParam query, String status, String keyword) {
        LambdaQueryWrapper<FlowDefinition> wrapper = new LambdaQueryWrapper<FlowDefinition>()
                .orderByDesc(FlowDefinition::getUpdateTime)
                .orderByDesc(FlowDefinition::getId);
        if (StringUtils.hasText(status)) {
            List<String> statuses = java.util.Arrays.stream(status.split(","))
                    .map(String::trim)
                    .filter(StringUtils::hasText)
                    .toList();
            if (statuses.size() == 1) {
                wrapper.eq(FlowDefinition::getStatus, statuses.get(0));
            } else if (!statuses.isEmpty()) {
                wrapper.in(FlowDefinition::getStatus, statuses);
            }
        }
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(FlowDefinition::getTitle, kw)
                    .or()
                    .like(FlowDefinition::getDefKey, kw)
                    .or()
                    .like(FlowDefinition::getCategory, kw));
        }
        Page<FlowDefinition> page = flowDefinitionMapper.selectPage(
                new Page<>(query.resolvedCurrent(), query.resolvedSize()), wrapper);
        List<FlowDefinitionSummaryResponse> records = page.getRecords().stream().map(this::toSummary).toList();
        return PageResponse.of(records, page.getTotal(), query);
    }

    private void replaceStructuredGraph(Long definitionId, WorkflowDslConverter.ConvertedGraph graph) {
        flowDefNodeMapper.delete(new LambdaQueryWrapper<FlowDefNode>().eq(FlowDefNode::getDefinitionId, definitionId));
        flowDefEdgeMapper.delete(new LambdaQueryWrapper<FlowDefEdge>().eq(FlowDefEdge::getDefinitionId, definitionId));
        for (FlowDefNode node : graph.nodes()) {
            node.setId(null);
            node.setDefinitionId(definitionId);
            flowDefNodeMapper.insert(node);
        }
        for (FlowDefEdge edge : graph.edges()) {
            edge.setId(null);
            edge.setDefinitionId(definitionId);
            flowDefEdgeMapper.insert(edge);
        }
    }

    private void ensureNoDraft(String defKey) {
        Long count = flowDefinitionMapper.selectCount(new LambdaQueryWrapper<FlowDefinition>()
                .eq(FlowDefinition::getDefKey, defKey)
                .eq(FlowDefinition::getStatus, WorkflowStatuses.DEF_DRAFT));
        if (count != null && count > 0) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_DSL_INVALID,
                    "result.WORKFLOW_DSL_INVALID",
                    "流程 DSL 校验失败：该定义键已存在草稿",
                    "该定义键已存在草稿");
        }
    }

    private int nextPublishedVersion(String defKey) {
        FlowDefinition latest = flowDefinitionMapper.selectOne(new LambdaQueryWrapper<FlowDefinition>()
                .eq(FlowDefinition::getDefKey, defKey)
                .ne(FlowDefinition::getStatus, WorkflowStatuses.DEF_DRAFT)
                .orderByDesc(FlowDefinition::getVersion)
                .last("LIMIT 1"));
        if (latest == null || latest.getVersion() == null || latest.getVersion() < 1) {
            return 1;
        }
        return latest.getVersion() + 1;
    }

    private void deprecatePublished(String defKey) {
        List<FlowDefinition> published = flowDefinitionMapper.selectList(new LambdaQueryWrapper<FlowDefinition>()
                .eq(FlowDefinition::getDefKey, defKey)
                .eq(FlowDefinition::getStatus, WorkflowStatuses.DEF_PUBLISHED));
        for (FlowDefinition item : published) {
            item.setStatus(WorkflowStatuses.DEF_DEPRECATED);
            flowDefinitionMapper.updateById(item);
        }
    }

    private FlowDefinition findCurrentPublished(String defKey) {
        return flowDefinitionMapper.selectOne(new LambdaQueryWrapper<FlowDefinition>()
                .eq(FlowDefinition::getDefKey, defKey)
                .eq(FlowDefinition::getStatus, WorkflowStatuses.DEF_PUBLISHED)
                .orderByDesc(FlowDefinition::getVersion)
                .last("LIMIT 1"));
    }

    private FlowDefinition requireDefinition(Long id) {
        FlowDefinition entity = flowDefinitionMapper.selectById(id);
        if (entity == null) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_DEFINITION_NOT_FOUND,
                    "result.WORKFLOW_DEFINITION_NOT_FOUND",
                    "流程定义不存在");
        }
        return entity;
    }

    private FlowDefinitionDetailResponse toDetail(FlowDefinition entity) {
        WorkflowDsl dsl;
        if (StringUtils.hasText(entity.getDslJson())) {
            dsl = dslConverter.fromJson(entity.getDslJson());
        } else {
            dsl = dslConverter.toDsl(
                    entity,
                    workflowDefinitionService.listNodes(entity.getId()),
                    workflowDefinitionService.listEdges(entity.getId()));
        }
        return new FlowDefinitionDetailResponse(
                entity.getId(),
                entity.getDefKey(),
                entity.getVersion(),
                entity.getStatus(),
                entity.getTitle(),
                entity.getCategory(),
                entity.getUrgency(),
                dsl,
                entity.getPublishedAt(),
                entity.getCreateTime(),
                entity.getUpdateTime());
    }

    private FlowDefinitionSummaryResponse toSummary(FlowDefinition entity) {
        return new FlowDefinitionSummaryResponse(
                entity.getId(),
                entity.getDefKey(),
                entity.getVersion(),
                entity.getStatus(),
                entity.getTitle(),
                entity.getCategory(),
                entity.getUrgency(),
                entity.getPublishedAt(),
                entity.getCreateTime(),
                entity.getUpdateTime());
    }

    private static WorkflowDsl withDefKey(WorkflowDsl dsl, String defKey) {
        WorkflowDsl.WorkflowDslMeta meta = dsl.meta();
        return new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta(
                        meta.title(), meta.category(), meta.urgency(), defKey, meta.dslVersion()),
                dsl.nodes(),
                dsl.edges());
    }
}
