package com.mtfm.deadman.component.process.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.common.page.PageParam;
import com.mtfm.deadman.common.page.PageResponse;
import com.mtfm.deadman.common.spi.RoleDisplayBridge;
import com.mtfm.deadman.common.spi.RoleDisplaySummary;
import com.mtfm.deadman.common.spi.UserDisplayBridge;
import com.mtfm.deadman.common.spi.UserDisplaySummary;
import com.mtfm.deadman.component.process.models.response.DeprecateDefinitionResponse;
import com.mtfm.deadman.component.process.models.response.DeprecationPreviewResponse;
import com.mtfm.deadman.component.process.models.response.FlowAssigneeRoleResponse;
import com.mtfm.deadman.component.process.models.response.FlowAssigneeUserResponse;
import com.mtfm.deadman.component.process.models.response.FlowDefPublishLogResponse;
import com.mtfm.deadman.component.process.models.response.FlowDefinitionAssigneeCatalogResponse;
import com.mtfm.deadman.component.process.models.response.ProcessDefinitionStatsResponse;
import com.mtfm.deadman.extension.workflow.dsl.WorkflowDsl;
import com.mtfm.deadman.extension.workflow.dsl.WorkflowDslConverter;
import com.mtfm.deadman.extension.workflow.entity.FlowDefEdge;
import com.mtfm.deadman.extension.workflow.entity.FlowDefNode;
import com.mtfm.deadman.extension.workflow.entity.FlowDefinition;
import com.mtfm.deadman.extension.workflow.entity.FlowInstance;
import com.mtfm.deadman.extension.workflow.entity.FlowToken;
import com.mtfm.deadman.extension.workflow.mapper.FlowDefEdgeMapper;
import com.mtfm.deadman.extension.workflow.mapper.FlowDefNodeMapper;
import com.mtfm.deadman.extension.workflow.mapper.FlowDefinitionMapper;
import com.mtfm.deadman.extension.workflow.mapper.FlowInstanceMapper;
import com.mtfm.deadman.extension.workflow.mapper.FlowTokenMapper;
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
    private final FlowInstanceMapper flowInstanceMapper;
    private final FlowTokenMapper flowTokenMapper;
    private final FlowDefNodeMapper flowDefNodeMapper;
    private final FlowDefEdgeMapper flowDefEdgeMapper;
    private final WorkflowDslConverter dslConverter;
    private final WorkflowPublishAuditService publishAuditService;
    private final WorkflowDefinitionService workflowDefinitionService;
    private final UserDisplayBridge userDisplayBridge;
    private final RoleDisplayBridge roleDisplayBridge;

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
     * 基于已有版本复制为新草稿（用于编辑已发布/历史版本）。
     *
     * @param id 源定义 ID
     * @return 新草稿详情
     */
    @Transactional(rollbackFor = Exception.class)
    public FlowDefinitionDetailResponse forkDraft(Long id) {
        FlowDefinition source = requireDefinition(id);
        ensureNoDraft(source.getDefKey());
        FlowDefinition draft = FlowDefinition.builder()
                .defKey(source.getDefKey())
                .version(0)
                .status(WorkflowStatuses.DEF_DRAFT)
                .title(source.getTitle())
                .category(source.getCategory())
                .urgency(source.getUrgency())
                .dslJson(source.getDslJson())
                .formSchemaJson(source.getFormSchemaJson())
                .build();
        flowDefinitionMapper.insert(draft);
        return toDetail(draft);
    }

    /**
     * 保存表单编排 Schema（草稿可写；已发布版本只读禁止改 Schema）。
     *
     * @param id             定义 ID
     * @param formSchemaJson Schema JSON
     * @return 更新后详情
     */
    @Transactional(rollbackFor = Exception.class)
    public FlowDefinitionDetailResponse saveFormSchema(Long id, String formSchemaJson) {
        FlowDefinition entity = requireDefinition(id);
        if (!WorkflowStatuses.DEF_DRAFT.equals(entity.getStatus())) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_DEFINITION_NOT_DRAFT,
                    "result.WORKFLOW_DEFINITION_NOT_DRAFT",
                    "仅草稿状态的流程定义可编辑表单");
        }
        entity.setFormSchemaJson(formSchemaJson);
        flowDefinitionMapper.updateById(entity);
        return toDetail(entity);
    }

    /**
     * 按定义键列出全部版本（含草稿/发布/废弃），按版本与更新时间倒序。
     *
     * @param defKey 定义键
     * @return 版本摘要列表
     */
    public List<FlowDefinitionSummaryResponse> listVersions(String defKey) {
        if (!StringUtils.hasText(defKey)) {
            return List.of();
        }
        List<FlowDefinition> rows = flowDefinitionMapper.selectList(new LambdaQueryWrapper<FlowDefinition>()
                .eq(FlowDefinition::getDefKey, defKey.trim())
                .orderByDesc(FlowDefinition::getVersion)
                .orderByDesc(FlowDefinition::getUpdateTime)
                .orderByDesc(FlowDefinition::getId));
        return rows.stream().map(this::toSummary).toList();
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
     * 列表页顶部统计：定义状态计数 + 运行中实例汇总。
     *
     * @return 统计结果
     */
    public ProcessDefinitionStatsResponse stats() {
        long draft = countDefinitions(WorkflowStatuses.DEF_DRAFT);
        long published = countDefinitions(WorkflowStatuses.DEF_PUBLISHED);
        long deprecated = countDefinitions(WorkflowStatuses.DEF_DEPRECATED);
        Long runningInstances = flowInstanceMapper.selectCount(new LambdaQueryWrapper<FlowInstance>()
                .eq(FlowInstance::getStatus, WorkflowStatuses.INSTANCE_RUNNING));
        List<ProcessDefinitionStatsResponse.RunningByDefKey> runningByDefKey = listRunningByDefKey();
        return new ProcessDefinitionStatsResponse(
                draft + published + deprecated,
                published,
                draft,
                deprecated,
                runningInstances == null ? 0L : runningInstances,
                runningByDefKey);
    }

    /**
     * 下线预览：统计该已发布版本上的运行中实例。
     *
     * @param id 定义 ID
     * @return 运行中实例数
     */
    public DeprecationPreviewResponse previewDeprecation(Long id) {
        FlowDefinition entity = requirePublished(id);
        return new DeprecationPreviewResponse(countRunning(entity.getId()));
    }

    /**
     * 下线已发布版本。平滑过渡只阻断新发起，在途实例继续绑定原定义；
     * 强制迁移把在途实例改绑到同键的另一已发布版本，节点不兼容则整单拒绝。
     *
     * @param id       定义 ID
     * @param strategy SMOOTH 或 MIGRATE
     * @return 下线结果
     */
    @Transactional(rollbackFor = Exception.class)
    public DeprecateDefinitionResponse deprecate(Long id, String strategy) {
        FlowDefinition entity = requirePublished(id);
        String normalized = strategy == null ? "" : strategy.trim();
        long running = countRunning(entity.getId());
        long migrated = 0L;
        Long targetId = null;
        if ("MIGRATE".equals(normalized)) {
            FlowDefinition target = findMigrateTarget(entity);
            if (target == null) {
                throw new BusinessException(
                        WorkflowErrorCodes.WORKFLOW_DEPRECATE_NO_TARGET,
                        "result.WORKFLOW_DEPRECATE_NO_TARGET",
                        "没有其他已发布版本可承接在途实例，请改用平滑过渡或先发布新版本");
            }
            migrated = migrateRunningInstances(entity, target);
            targetId = target.getId();
        } else if (!"SMOOTH".equals(normalized)) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_DEPRECATE_STRATEGY_INVALID,
                    "result.WORKFLOW_DEPRECATE_STRATEGY_INVALID",
                    "下线策略无效");
        }
        entity.setStatus(WorkflowStatuses.DEF_DEPRECATED);
        flowDefinitionMapper.updateById(entity);
        return new DeprecateDefinitionResponse(
                entity.getId(),
                entity.getStatus(),
                normalized,
                running,
                migrated,
                targetId);
    }

    /**
     * 删除流程定义。已绑定流程实例的版本保留，避免归档和运行记录失去定义。
     *
     * @param id 定义 ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        requireDefinition(id);
        Long used = flowInstanceMapper.selectCount(new LambdaQueryWrapper<FlowInstance>()
                .eq(FlowInstance::getDefinitionId, id));
        if (used != null && used > 0) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_DEFINITION_IN_USE,
                    "result.WORKFLOW_DEFINITION_IN_USE",
                    "该流程定义已产生流程实例，不能删除");
        }
        flowDefNodeMapper.delete(new LambdaQueryWrapper<FlowDefNode>().eq(FlowDefNode::getDefinitionId, id));
        flowDefEdgeMapper.delete(new LambdaQueryWrapper<FlowDefEdge>().eq(FlowDefEdge::getDefinitionId, id));
        flowDefinitionMapper.deleteById(id);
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
        return page(query, status, keyword, null);
    }

    /**
     * 分页列表（可按状态、关键词、定义键筛选）。
     *
     * @param query   分页参数
     * @param status  状态，支持逗号分隔
     * @param keyword 标题 / 定义键 / 分类模糊匹配
     * @param defKey  精确匹配定义键（版本列表场景）
     * @return 分页结果
     */
    public PageResponse<FlowDefinitionSummaryResponse> page(
            PageParam query, String status, String keyword, String defKey) {
        LambdaQueryWrapper<FlowDefinition> wrapper = buildListWrapper(status, keyword, defKey);
        Page<FlowDefinition> page = flowDefinitionMapper.selectPage(
                new Page<>(query.resolvedCurrent(), query.resolvedSize()), wrapper);
        List<FlowDefinitionSummaryResponse> records = page.getRecords().stream().map(this::toSummary).toList();
        return PageResponse.of(records, page.getTotal(), query);
    }

    /**
     * 按状态全量列表（无分页；发起页等需要一次取齐已发布定义）。
     *
     * @param status 状态，支持逗号分隔（如 {@code PUBLISHED}）；调用方须保证非空
     * @return 摘要列表，按更新时间倒序
     */
    public List<FlowDefinitionSummaryResponse> listByStatus(String status) {
        List<FlowDefinition> rows = flowDefinitionMapper.selectList(buildListWrapper(status, null, null));
        return rows.stream().map(this::toSummary).toList();
    }

    /**
     * 扫描定义 DSL 中的 USER / ROLE 审批人引用，批量补全展示信息（供发起预览，避免前端全量拉用户/角色）。
     *
     * @param id 定义 ID
     * @return 审批人目录
     */
    public FlowDefinitionAssigneeCatalogResponse assigneeCatalog(Long id) {
        FlowDefinition entity = requireDefinition(id);
        WorkflowDsl dsl = loadDsl(entity);
        Set<Long> userIds = new LinkedHashSet<>();
        Set<String> roleCodes = new LinkedHashSet<>();
        if (dsl.nodes() != null) {
            for (WorkflowDsl.WorkflowDslNode node : dsl.nodes()) {
                if (node == null || !StringUtils.hasText(node.assigneeType())) {
                    continue;
                }
                String type = node.assigneeType().trim().toUpperCase(Locale.ROOT);
                if (!StringUtils.hasText(node.assigneeRef())) {
                    continue;
                }
                if ("USER".equals(type)) {
                    for (String part : node.assigneeRef().trim().split("[,，\\s]+")) {
                        if (!StringUtils.hasText(part)) {
                            continue;
                        }
                        try {
                            userIds.add(Long.parseLong(part.trim()));
                        } catch (NumberFormatException ignored) {
                            // 非数字引用忽略，前端仍可展示原始 ref
                        }
                    }
                } else if ("ROLE".equals(type)) {
                    roleCodes.add(node.assigneeRef().trim());
                }
            }
        }

        List<FlowAssigneeUserResponse> users = Collections.emptyList();
        if (!userIds.isEmpty()) {
            Map<Long, UserDisplaySummary> summaries = userDisplayBridge.findSummariesByIds(userIds);
            users = userIds.stream()
                    .map(summaries::get)
                    .filter(Objects::nonNull)
                    .map(summary -> new FlowAssigneeUserResponse(
                            summary.userId(),
                            summary.userCode(),
                            summary.nickname(),
                            summary.username(),
                            summary.avatarFileId(),
                            summary.primaryDepartmentName(),
                            summary.primaryPositionName()))
                    .toList();
        }

        List<FlowAssigneeRoleResponse> roles = Collections.emptyList();
        if (!roleCodes.isEmpty()) {
            Map<String, RoleDisplaySummary> summaries = roleDisplayBridge.findSummariesByCodes(roleCodes);
            roles = roleCodes.stream()
                    .map(summaries::get)
                    .filter(Objects::nonNull)
                    .map(summary -> new FlowAssigneeRoleResponse(
                            summary.roleId(), summary.roleCode(), summary.roleName()))
                    .toList();
        }
        return new FlowDefinitionAssigneeCatalogResponse(users, roles);
    }

    private LambdaQueryWrapper<FlowDefinition> buildListWrapper(String status, String keyword, String defKey) {
        LambdaQueryWrapper<FlowDefinition> wrapper = new LambdaQueryWrapper<FlowDefinition>()
                .orderByDesc(FlowDefinition::getUpdateTime)
                .orderByDesc(FlowDefinition::getId);
        if (StringUtils.hasText(defKey)) {
            wrapper.eq(FlowDefinition::getDefKey, defKey.trim());
        }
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
        return wrapper;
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

    /**
     * 按状态统计定义数量。
     *
     * @param status 定义状态
     * @return 数量
     */
    private long countDefinitions(String status) {
        Long count = flowDefinitionMapper.selectCount(new LambdaQueryWrapper<FlowDefinition>()
                .eq(FlowDefinition::getStatus, status));
        return count == null ? 0L : count;
    }

    /**
     * 按定义键汇总运行中实例数。
     *
     * @return 定义键 → 在途笔数
     */
    private List<ProcessDefinitionStatsResponse.RunningByDefKey> listRunningByDefKey() {
        QueryWrapper<FlowInstance> wrapper = new QueryWrapper<>();
        wrapper.select("def_key AS defKey", "COUNT(*) AS cnt")
                .eq("status", WorkflowStatuses.INSTANCE_RUNNING)
                .groupBy("def_key");
        List<Map<String, Object>> rows = flowInstanceMapper.selectMaps(wrapper);
        List<ProcessDefinitionStatsResponse.RunningByDefKey> result = new ArrayList<>();
        if (rows == null || rows.isEmpty()) {
            return result;
        }
        for (Map<String, Object> row : rows) {
            Object key = row.get("defKey");
            if (key == null) {
                key = row.get("def_key");
            }
            if (key == null || !StringUtils.hasText(String.valueOf(key))) {
                continue;
            }
            result.add(new ProcessDefinitionStatsResponse.RunningByDefKey(
                    String.valueOf(key),
                    toLong(row.get("cnt"))));
        }
        return result;
    }

    private static long toLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value == null) {
            return 0L;
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException ex) {
            return 0L;
        }
    }

    /**
     * 统计仍绑定在该定义版本上的运行中实例。
     *
     * @param definitionId 定义 ID
     * @return 运行中实例数
     */
    private long countRunning(Long definitionId) {
        Long count = flowInstanceMapper.selectCount(new LambdaQueryWrapper<FlowInstance>()
                .eq(FlowInstance::getDefinitionId, definitionId)
                .eq(FlowInstance::getStatus, WorkflowStatuses.INSTANCE_RUNNING));
        return count == null ? 0L : count;
    }

    /**
     * 同定义键下、除自身以外的最新已发布版本。
     *
     * @param source 待下线定义
     * @return 迁移目标，没有则为 null
     */
    private FlowDefinition findMigrateTarget(FlowDefinition source) {
        return flowDefinitionMapper.selectOne(new LambdaQueryWrapper<FlowDefinition>()
                .eq(FlowDefinition::getDefKey, source.getDefKey())
                .eq(FlowDefinition::getStatus, WorkflowStatuses.DEF_PUBLISHED)
                .ne(FlowDefinition::getId, source.getId())
                .orderByDesc(FlowDefinition::getVersion)
                .orderByDesc(FlowDefinition::getId)
                .last("LIMIT 1"));
    }

    /**
     * 把运行中实例改绑到目标版本。活跃令牌或当前节点不在目标拓扑中时拒绝迁移。
     *
     * @param source 待下线定义
     * @param target 承接版本
     * @return 改绑实例数
     */
    private long migrateRunningInstances(FlowDefinition source, FlowDefinition target) {
        List<FlowInstance> running = flowInstanceMapper.selectList(new LambdaQueryWrapper<FlowInstance>()
                .eq(FlowInstance::getDefinitionId, source.getId())
                .eq(FlowInstance::getStatus, WorkflowStatuses.INSTANCE_RUNNING));
        if (running.isEmpty()) {
            return 0L;
        }
        Set<String> targetCodes = new HashSet<>();
        for (FlowDefNode node : workflowDefinitionService.listNodes(target.getId())) {
            if (StringUtils.hasText(node.getNodeCode())) {
                targetCodes.add(node.getNodeCode());
            }
        }
        List<Long> instanceIds = running.stream().map(FlowInstance::getId).toList();
        Set<String> liveCodes = new HashSet<>();
        for (FlowInstance instance : running) {
            if (StringUtils.hasText(instance.getCurrentNodeCode())) {
                liveCodes.add(instance.getCurrentNodeCode());
            }
        }
        List<FlowToken> tokens = flowTokenMapper.selectList(new LambdaQueryWrapper<FlowToken>()
                .in(FlowToken::getInstanceId, instanceIds)
                .in(FlowToken::getStatus, WorkflowStatuses.TOKEN_ACTIVE, WorkflowStatuses.TOKEN_WAIT));
        for (FlowToken token : tokens) {
            if (StringUtils.hasText(token.getNodeCode())) {
                liveCodes.add(token.getNodeCode());
            }
        }
        for (String code : liveCodes) {
            if (!targetCodes.contains(code)) {
                throw new BusinessException(
                        WorkflowErrorCodes.WORKFLOW_DEPRECATE_INCOMPATIBLE,
                        "result.WORKFLOW_DEPRECATE_INCOMPATIBLE",
                        "在途节点与目标版本不兼容，需人工处理后再迁移：" + code,
                        code);
            }
        }
        for (FlowInstance instance : running) {
            instance.setDefinitionId(target.getId());
            instance.setDefVersion(target.getVersion());
            flowInstanceMapper.updateById(instance);
        }
        return running.size();
    }

    /**
     * 读取已发布定义，其他状态不能下线。
     *
     * @param id 定义 ID
     * @return 已发布定义
     */
    private FlowDefinition requirePublished(Long id) {
        FlowDefinition entity = requireDefinition(id);
        if (!WorkflowStatuses.DEF_PUBLISHED.equals(entity.getStatus())) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_DEFINITION_NOT_PUBLISHED,
                    "result.WORKFLOW_DEFINITION_NOT_PUBLISHED",
                    "仅运行中的已发布版本可以下线");
        }
        return entity;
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
        WorkflowDsl dsl = loadDsl(entity);
        return new FlowDefinitionDetailResponse(
                entity.getId(),
                entity.getDefKey(),
                entity.getVersion(),
                entity.getStatus(),
                entity.getTitle(),
                entity.getCategory(),
                entity.getUrgency(),
                dsl,
                entity.getFormSchemaJson(),
                entity.getPublishedAt(),
                entity.getCreateTime(),
                entity.getUpdateTime());
    }

    private WorkflowDsl loadDsl(FlowDefinition entity) {
        if (StringUtils.hasText(entity.getDslJson())) {
            return dslConverter.fromJson(entity.getDslJson());
        }
        return dslConverter.toDsl(
                entity,
                workflowDefinitionService.listNodes(entity.getId()),
                workflowDefinitionService.listEdges(entity.getId()));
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
                        meta.title(),
                        meta.category(),
                        meta.urgency(),
                        defKey,
                        meta.dslVersion(),
                        meta.startScopeType(),
                        meta.startScopeRefs()),
                dsl.nodes(),
                dsl.edges());
    }
}
