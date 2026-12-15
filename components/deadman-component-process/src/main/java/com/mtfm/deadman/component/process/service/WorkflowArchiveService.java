package com.mtfm.deadman.component.process.service;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.common.page.PageParam;
import com.mtfm.deadman.common.page.PageResponse;
import com.mtfm.deadman.component.process.archive.ArchiveSnapshotRouter;
import com.mtfm.deadman.component.process.archive.ArchiveSnapshotV1;
import com.mtfm.deadman.component.process.archive.ArchiveSnapshotV2;
import com.mtfm.deadman.component.process.archive.WorkflowArchiveSnapshotFactory;
import com.mtfm.deadman.component.process.entity.FlowArchive;
import com.mtfm.deadman.component.process.mapper.FlowArchiveMapper;
import com.mtfm.deadman.extension.workflow.entity.FlowDefinition;
import com.mtfm.deadman.extension.workflow.entity.FlowInstance;
import com.mtfm.deadman.extension.workflow.entity.FlowTask;
import com.mtfm.deadman.extension.workflow.entity.FlowVar;
import com.mtfm.deadman.extension.workflow.mapper.FlowInstanceMapper;
import com.mtfm.deadman.extension.workflow.mapper.FlowTaskMapper;
import com.mtfm.deadman.extension.workflow.mapper.FlowVarMapper;
import com.mtfm.deadman.extension.workflow.models.response.FlowFormFieldView;
import com.mtfm.deadman.extension.workflow.service.WorkflowDefinitionService;
import com.mtfm.deadman.extension.workflow.spi.WorkflowDisplayEnricher;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;
import com.mtfm.deadman.extension.workflow.support.WorkflowFormDisplayAssembler;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;
import com.mtfm.deadman.component.process.models.response.FlowArchiveDetailResponse;
import com.mtfm.deadman.component.process.models.response.FlowArchiveSummaryResponse;

import lombok.RequiredArgsConstructor;

/**
 * 流程归档（组件高级能力）：终态冻结快照生成与只读查询；不嵌入引擎推进内核。
 */
@Service
@RequiredArgsConstructor
public class WorkflowArchiveService {

    private final FlowArchiveMapper flowArchiveMapper;
    private final FlowInstanceMapper flowInstanceMapper;
    private final FlowTaskMapper flowTaskMapper;
    private final FlowVarMapper flowVarMapper;
    private final WorkflowDefinitionService definitionService;
    private final WorkflowArchiveSnapshotFactory snapshotFactory;
    private final ArchiveSnapshotRouter archiveSnapshotRouter;
    private final WorkflowDisplayEnricher displayEnricher;
    private final WorkflowFormDisplayAssembler formDisplayAssembler;

    /**
     * 若实例已终态且尚未归档，则生成快照；已存在则返回现有记录。
     *
     * @param instanceId 实例 ID
     * @return 归档实体
     */
    @Transactional(rollbackFor = Exception.class)
    public FlowArchive archiveIfAbsent(Long instanceId) {
        FlowArchive existing = findByInstanceId(instanceId);
        if (existing != null) {
            return existing;
        }
        FlowInstance instance = requireInstance(instanceId);
        ensureEnded(instance);
        return insertArchive(instance);
    }

    /**
     * 存量补档：等同 {@link #archiveIfAbsent(Long)}。
     *
     * @param instanceId 实例 ID
     * @return 归档详情
     */
    @Transactional(rollbackFor = Exception.class)
    public FlowArchiveDetailResponse rebuild(Long instanceId) {
        return toDetail(archiveIfAbsent(instanceId));
    }

    /**
     * 归档分页。
     *
     * @param query         分页
     * @param status        状态（可逗号分隔）
     * @param starterUserId 发起人
     * @param keyword       流水号 / 定义键 / 快照标题模糊
     * @return 分页结果
     */
    public PageResponse<FlowArchiveSummaryResponse> pageArchives(
            PageParam query, String status, Long starterUserId, String keyword) {
        LambdaQueryWrapper<FlowArchive> wrapper = new LambdaQueryWrapper<FlowArchive>()
                .orderByDesc(FlowArchive::getArchivedAt)
                .orderByDesc(FlowArchive::getId);
        if (StringUtils.hasText(status)) {
            List<String> statuses = Arrays.stream(status.split(","))
                    .map(s -> s.trim().toUpperCase())
                    .filter(StringUtils::hasText)
                    .distinct()
                    .toList();
            if (!statuses.isEmpty()) {
                wrapper.in(FlowArchive::getStatus, statuses);
            }
        }
        if (starterUserId != null) {
            wrapper.eq(FlowArchive::getStarterUserId, starterUserId);
        }
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(FlowArchive::getBizNo, kw)
                    .or()
                    .like(FlowArchive::getDefKey, kw)
                    .or()
                    .like(FlowArchive::getSnapshotJson, kw));
        }
        Page<FlowArchive> page = flowArchiveMapper.selectPage(
                new Page<>(query.resolvedCurrent(), query.resolvedSize()), wrapper);
        if (page.getRecords().isEmpty()) {
            return PageResponse.of(List.of(), page.getTotal(), query);
        }
        Map<Long, String> nicknames = displayEnricher.nicknamesByIds(
                page.getRecords().stream().map(FlowArchive::getStarterUserId).filter(Objects::nonNull).distinct().toList());
        List<FlowArchiveSummaryResponse> records = page.getRecords().stream()
                .map(row -> toSummary(row, nicknames))
                .toList();
        return PageResponse.of(records, page.getTotal(), query);
    }

    /**
     * 按归档 ID 查详情。
     *
     * @param archiveId 归档 ID
     * @return 详情
     */
    public FlowArchiveDetailResponse getById(Long archiveId) {
        FlowArchive archive = flowArchiveMapper.selectById(archiveId);
        if (archive == null) {
            throw notFound();
        }
        return toDetail(archive);
    }

    /**
     * 按实例 ID 查归档详情。
     *
     * @param instanceId 实例 ID
     * @return 详情
     */
    public FlowArchiveDetailResponse getByInstanceId(Long instanceId) {
        FlowArchive archive = findByInstanceId(instanceId);
        if (archive == null) {
            throw notFound();
        }
        return toDetail(archive);
    }

    private FlowArchive insertArchive(FlowInstance instance) {
        FlowDefinition definition = definitionService.requireDefinitionPublic(instance.getDefinitionId());
        List<FlowTask> tasks = flowTaskMapper.selectList(new LambdaQueryWrapper<FlowTask>()
                .eq(FlowTask::getInstanceId, instance.getId())
                .and(w -> w.eq(FlowTask::getTaskKind, WorkflowStatuses.TASK_KIND_APPROVE)
                        .or()
                        .eq(FlowTask::getTaskKind, WorkflowStatuses.TASK_KIND_SYSTEM)
                        .or()
                        .isNull(FlowTask::getTaskKind)
                        .or()
                        .eq(FlowTask::getTaskKind, ""))
                .orderByAsc(FlowTask::getCreateTime)
                .orderByAsc(FlowTask::getId));
        List<FlowVar> variables = flowVarMapper.selectList(new LambdaQueryWrapper<FlowVar>()
                .eq(FlowVar::getInstanceId, instance.getId())
                .orderByAsc(FlowVar::getId));
        Map<Long, String> nicknames = displayEnricher.nicknamesByIds(collectUserIds(instance, tasks));
        LocalDateTime archivedAt = LocalDateTime.now();
        ArchiveSnapshotV2 snapshot =
                snapshotFactory.build(instance, definition, tasks, variables, nicknames, archivedAt);
        FlowArchive archive = FlowArchive.builder()
                .instanceId(instance.getId())
                .bizNo(instance.getBizNo())
                .definitionId(instance.getDefinitionId())
                .defKey(instance.getDefKey())
                .defVersion(instance.getDefVersion())
                .status(instance.getStatus())
                .starterUserId(instance.getStarterUserId())
                .schemaVersion(WorkflowArchiveSnapshotFactory.SCHEMA_VERSION)
                .snapshotJson(snapshotFactory.toJson(snapshot))
                .archivedAt(archivedAt)
                .build();
        flowArchiveMapper.insert(archive);
        return archive;
    }

    private FlowArchive findByInstanceId(Long instanceId) {
        return flowArchiveMapper.selectOne(new LambdaQueryWrapper<FlowArchive>()
                .eq(FlowArchive::getInstanceId, instanceId)
                .last("LIMIT 1"));
    }

    private FlowInstance requireInstance(Long instanceId) {
        FlowInstance instance = flowInstanceMapper.selectById(instanceId);
        if (instance == null) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_INSTANCE_NOT_FOUND,
                    "result.WORKFLOW_INSTANCE_NOT_FOUND",
                    "流程实例不存在");
        }
        return instance;
    }

    private static void ensureEnded(FlowInstance instance) {
        if (!WorkflowStatuses.INSTANCE_COMPLETED.equals(instance.getStatus())
                && !WorkflowStatuses.INSTANCE_REJECTED.equals(instance.getStatus())) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_ARCHIVE_INSTANCE_NOT_ENDED,
                    "result.WORKFLOW_ARCHIVE_INSTANCE_NOT_ENDED",
                    "仅终态实例可归档");
        }
    }

    private FlowArchiveSummaryResponse toSummary(FlowArchive archive, Map<Long, String> nicknames) {
        String title = null;
        try {
            Object parsed = archiveSnapshotRouter.parse(archive.getSchemaVersion(), archive.getSnapshotJson());
            if (parsed instanceof ArchiveSnapshotV2 v2 && v2.definition() != null) {
                title = v2.definition().title();
            } else if (parsed instanceof ArchiveSnapshotV1 v1 && v1.definition() != null) {
                title = v1.definition().title();
            }
        } catch (RuntimeException ignored) {
            // 列表标题降级为空
        }
        return new FlowArchiveSummaryResponse(
                archive.getId(),
                archive.getInstanceId(),
                archive.getBizNo(),
                archive.getDefKey(),
                archive.getDefVersion(),
                title,
                archive.getStatus(),
                archive.getStarterUserId(),
                nicknames.get(archive.getStarterUserId()),
                archive.getSchemaVersion(),
                archive.getArchivedAt());
    }

    private FlowArchiveDetailResponse toDetail(FlowArchive archive) {
        Map<Long, String> nicknames = displayEnricher.nicknamesByIds(
                archive.getStarterUserId() == null ? List.of() : List.of(archive.getStarterUserId()));
        Object snapshot = archiveSnapshotRouter.parse(archive.getSchemaVersion(), archive.getSnapshotJson());
        String formJson = extractFormJson(snapshot);
        String formSchemaJson = null;
        try {
            formSchemaJson = definitionService
                    .requireDefinitionPublic(archive.getDefinitionId())
                    .getFormSchemaJson();
        } catch (Exception ignored) {
            // 定义已删时仍返回快照，表单仅按原始 JSON 兜底展示
        }
        List<FlowFormFieldView> formFields = formDisplayAssembler.assemble(formJson, formSchemaJson);
        return new FlowArchiveDetailResponse(
                archive.getId(),
                archive.getInstanceId(),
                archive.getBizNo(),
                archive.getDefinitionId(),
                archive.getDefKey(),
                archive.getDefVersion(),
                archive.getStatus(),
                archive.getStarterUserId(),
                nicknames.get(archive.getStarterUserId()),
                archive.getSchemaVersion(),
                archive.getArchivedAt(),
                snapshot,
                archive.getSnapshotJson(),
                formFields);
    }

    private static String extractFormJson(Object snapshot) {
        if (snapshot instanceof ArchiveSnapshotV1 v1 && v1.instance() != null) {
            return v1.instance().formJson();
        }
        if (snapshot instanceof ArchiveSnapshotV2 v2 && v2.instance() != null) {
            return v2.instance().formJson();
        }
        return null;
    }

    private static List<Long> collectUserIds(FlowInstance instance, List<FlowTask> tasks) {
        return Stream.concat(
                        Stream.of(instance.getStarterUserId()),
                        tasks.stream().map(FlowTask::getAssigneeUserId))
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
    }

    private static BusinessException notFound() {
        return new BusinessException(
                WorkflowErrorCodes.WORKFLOW_ARCHIVE_NOT_FOUND,
                "result.WORKFLOW_ARCHIVE_NOT_FOUND",
                "流程归档不存在");
    }
}
