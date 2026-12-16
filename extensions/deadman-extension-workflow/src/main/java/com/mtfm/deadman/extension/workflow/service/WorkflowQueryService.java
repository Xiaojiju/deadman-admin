package com.mtfm.deadman.extension.workflow.service;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.common.page.PageParam;
import com.mtfm.deadman.common.page.PageResponse;
import com.mtfm.deadman.extension.workflow.entity.FlowDefinition;
import com.mtfm.deadman.extension.workflow.entity.FlowInstance;
import com.mtfm.deadman.extension.workflow.entity.FlowTask;
import com.mtfm.deadman.extension.workflow.mapper.FlowDefinitionMapper;
import com.mtfm.deadman.extension.workflow.mapper.FlowInstanceMapper;
import com.mtfm.deadman.extension.workflow.mapper.FlowTaskMapper;
import com.mtfm.deadman.extension.workflow.spi.WorkflowDisplayEnricher;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;
import com.mtfm.deadman.extension.workflow.support.WorkflowFormDisplayAssembler;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;
import com.mtfm.deadman.extension.workflow.models.response.FlowFormFieldView;
import com.mtfm.deadman.extension.workflow.models.response.FlowInstanceDetailResponse;
import com.mtfm.deadman.extension.workflow.models.response.FlowInstanceSummaryResponse;
import com.mtfm.deadman.extension.workflow.models.response.FlowTaskResponse;

import lombok.RequiredArgsConstructor;

/**
 * 流程读模型：详情、分页、任务列表与 VO 投影。
 */
@Service
@RequiredArgsConstructor
public class WorkflowQueryService {

    private final WorkflowDefinitionService definitionService;
    private final FlowDefinitionMapper flowDefinitionMapper;
    private final FlowInstanceMapper flowInstanceMapper;
    private final FlowTaskMapper flowTaskMapper;
    private final WorkflowDisplayEnricher displayEnricher;
    private final WorkflowFormDisplayAssembler formDisplayAssembler;

    /**
     * 实例详情（含审批时间轴）。
     *
     * @param instanceId 实例 ID
     * @return 详情
     */
    public FlowInstanceDetailResponse getInstanceDetail(Long instanceId) {
        FlowInstance instance = requireInstance(instanceId);
        FlowDefinition definition = definitionService.requireDefinitionPublic(instance.getDefinitionId());
        // 时间轴：审批待办 + 系统留痕（如出站跳过）；抄送另有独立列表
        List<FlowTask> tasks = flowTaskMapper.selectList(new LambdaQueryWrapper<FlowTask>()
                .eq(FlowTask::getInstanceId, instanceId)
                .and(w -> w.eq(FlowTask::getTaskKind, WorkflowStatuses.TASK_KIND_APPROVE)
                        .or()
                        .eq(FlowTask::getTaskKind, WorkflowStatuses.TASK_KIND_SYSTEM)
                        .or()
                        .isNull(FlowTask::getTaskKind)
                        .or()
                        .eq(FlowTask::getTaskKind, ""))
                .orderByAsc(FlowTask::getCreateTime)
                .orderByAsc(FlowTask::getId));
        Map<Long, String> nicknames = displayEnricher.nicknamesByIds(collectUserIds(instance, tasks));
        List<FlowTaskResponse> timeline = tasks.stream()
                .map(t -> toTaskResponse(t, instance, definition.getTitle(), nicknames))
                .toList();
        List<FlowFormFieldView> formFields = formDisplayAssembler.assemble(
                instance.getFormJson(), definition.getFormSchemaJson());
        return new FlowInstanceDetailResponse(
                instance.getId(),
                instance.getDefinitionId(),
                instance.getDefKey(),
                instance.getDefVersion(),
                definition.getTitle(),
                instance.getBizNo(),
                instance.getStatus(),
                instance.getStarterUserId(),
                nicknames.get(instance.getStarterUserId()),
                instance.getCurrentNodeCode(),
                instance.getFormJson(),
                formFields,
                instance.getStartedAt(),
                instance.getEndedAt(),
                timeline);
    }

    /**
     * 流程实例分页。
     *
     * @param query         分页
     * @param status        状态（逗号分隔）
     * @param starterUserId 发起人
     * @param keyword       关键字
     * @return 摘要分页
     */
    public PageResponse<FlowInstanceSummaryResponse> pageInstances(
            PageParam query, String status, Long starterUserId, String keyword) {
        LambdaQueryWrapper<FlowInstance> wrapper = new LambdaQueryWrapper<FlowInstance>()
                .orderByDesc(FlowInstance::getStartedAt)
                .orderByDesc(FlowInstance::getId);
        if (StringUtils.hasText(status)) {
            List<String> statuses = Arrays.stream(status.split(","))
                    .map(s -> s.trim().toUpperCase())
                    .filter(StringUtils::hasText)
                    .distinct()
                    .toList();
            if (!statuses.isEmpty()) {
                wrapper.in(FlowInstance::getStatus, statuses);
            }
        }
        if (starterUserId != null) {
            wrapper.eq(FlowInstance::getStarterUserId, starterUserId);
        }
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            List<Long> titleMatchedDefIds = flowDefinitionMapper
                    .selectList(new LambdaQueryWrapper<FlowDefinition>().like(FlowDefinition::getTitle, kw))
                    .stream()
                    .map(FlowDefinition::getId)
                    .distinct()
                    .toList();
            wrapper.and(w -> {
                w.like(FlowInstance::getBizNo, kw).or().like(FlowInstance::getDefKey, kw);
                if (!titleMatchedDefIds.isEmpty()) {
                    w.or().in(FlowInstance::getDefinitionId, titleMatchedDefIds);
                }
            });
        }
        Page<FlowInstance> page = flowInstanceMapper.selectPage(
                new Page<>(query.resolvedCurrent(), query.resolvedSize()), wrapper);
        if (page.getRecords().isEmpty()) {
            return PageResponse.of(List.of(), page.getTotal(), query);
        }
        List<Long> defIds = page.getRecords().stream().map(FlowInstance::getDefinitionId).distinct().toList();
        Map<Long, String> titles = defIds.stream()
                .map(definitionService::requireDefinitionPublic)
                .collect(Collectors.toMap(FlowDefinition::getId, FlowDefinition::getTitle, (a, b) -> a));
        Map<Long, String> nicknames = displayEnricher.nicknamesByIds(
                page.getRecords().stream()
                        .map(FlowInstance::getStarterUserId)
                        .filter(Objects::nonNull)
                        .distinct()
                        .toList());
        List<FlowInstanceSummaryResponse> records = page.getRecords().stream()
                .map(inst -> new FlowInstanceSummaryResponse(
                        inst.getId(),
                        inst.getBizNo(),
                        inst.getDefKey(),
                        titles.get(inst.getDefinitionId()),
                        inst.getStatus(),
                        inst.getStarterUserId(),
                        nicknames.get(inst.getStarterUserId()),
                        inst.getStartedAt(),
                        inst.getEndedAt()))
                .toList();
        return PageResponse.of(records, page.getTotal(), query);
    }

    /**
     * 我的任务分页。
     *
     * @param userId 用户
     * @param status 状态
     * @param kind   种类
     * @param query  分页
     * @return 任务分页
     */
    /**
     * 统计当前用户任务数量（不拉明细）。
     *
     * @param userId 用户 ID
     * @param status 状态筛选（可空）
     * @param kind   任务种类（可空）
     * @return 数量
     */
    public long countMyTasks(Long userId, String status, String kind) {
        return nullToZero(flowTaskMapper.selectCount(buildMyTasksWrapper(userId, status, kind)));
    }

    public PageResponse<FlowTaskResponse> pageMyTasks(Long userId, String status, String kind, PageParam query) {
        LambdaQueryWrapper<FlowTask> wrapper = buildMyTasksWrapper(userId, status, kind)
                .orderByDesc(FlowTask::getCreateTime)
                .orderByDesc(FlowTask::getId);
        Page<FlowTask> page = flowTaskMapper.selectPage(
                new Page<>(query.resolvedCurrent(), query.resolvedSize()), wrapper);
        if (page.getRecords().isEmpty()) {
            return PageResponse.of(List.of(), page.getTotal(), query);
        }
        List<Long> instanceIds = page.getRecords().stream().map(FlowTask::getInstanceId).distinct().toList();
        Map<Long, FlowInstance> instances = flowInstanceMapper.selectByIds(instanceIds).stream()
                .collect(Collectors.toMap(FlowInstance::getId, Function.identity(), (a, b) -> a));
        List<Long> defIds = instances.values().stream().map(FlowInstance::getDefinitionId).distinct().toList();
        Map<Long, String> titles = defIds.stream()
                .map(definitionService::requireDefinitionPublic)
                .collect(Collectors.toMap(FlowDefinition::getId, FlowDefinition::getTitle, (a, b) -> a));
        Map<Long, String> nicknames = displayEnricher.nicknamesByIds(
                page.getRecords().stream().map(FlowTask::getAssigneeUserId).distinct().toList());
        List<FlowTaskResponse> records = page.getRecords().stream()
                .map(t -> {
                    FlowInstance inst = instances.get(t.getInstanceId());
                    String title = inst == null ? null : titles.get(inst.getDefinitionId());
                    return toTaskResponse(t, inst, title, nicknames);
                })
                .toList();
        return PageResponse.of(records, page.getTotal(), query);
    }

    /**
     * 单任务视图（抄送已阅等）。
     *
     * @param task       任务
     * @param instance   实例
     * @param defTitle   标题
     * @param nicknames  昵称
     * @return VO
     */
    public FlowTaskResponse toTaskResponse(
            FlowTask task, FlowInstance instance, String defTitle, Map<Long, String> nicknames) {
        return new FlowTaskResponse(
                task.getId(),
                task.getInstanceId(),
                instance == null ? null : instance.getBizNo(),
                instance == null ? null : instance.getDefKey(),
                defTitle,
                task.getNodeCode(),
                task.getNodeName(),
                normalizeTaskKind(task.getTaskKind()),
                task.getSourceTaskId(),
                task.getStatus(),
                task.getAssigneeUserId(),
                nicknames.get(task.getAssigneeUserId()),
                task.getCommentText(),
                task.getDueTime(),
                task.getCompletedAt(),
                task.getCreateTime());
    }

    /**
     * 加载实例（不存在则抛错）。
     *
     * @param instanceId 实例 ID
     * @return 实例
     */
    public FlowInstance requireInstance(Long instanceId) {
        FlowInstance instance = flowInstanceMapper.selectById(instanceId);
        if (instance == null) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_INSTANCE_NOT_FOUND,
                    "result.WORKFLOW_INSTANCE_NOT_FOUND",
                    "流程实例不存在");
        }
        return instance;
    }

    private static String normalizeTaskKind(String taskKind) {
        return StringUtils.hasText(taskKind) ? taskKind.trim().toUpperCase() : WorkflowStatuses.TASK_KIND_APPROVE;
    }

    private LambdaQueryWrapper<FlowTask> buildMyTasksWrapper(Long userId, String status, String kind) {
        String taskKind = StringUtils.hasText(kind)
                ? kind.trim().toUpperCase()
                : WorkflowStatuses.TASK_KIND_APPROVE;
        LambdaQueryWrapper<FlowTask> wrapper = new LambdaQueryWrapper<FlowTask>()
                .eq(FlowTask::getAssigneeUserId, userId);
        if (WorkflowStatuses.TASK_KIND_CC.equals(taskKind)) {
            wrapper.eq(FlowTask::getTaskKind, WorkflowStatuses.TASK_KIND_CC);
        } else {
            wrapper.and(w -> w.eq(FlowTask::getTaskKind, WorkflowStatuses.TASK_KIND_APPROVE)
                    .or()
                    .isNull(FlowTask::getTaskKind)
                    .or()
                    .eq(FlowTask::getTaskKind, ""));
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(FlowTask::getStatus, status.trim().toUpperCase());
        }
        return wrapper;
    }

    private static long nullToZero(Long value) {
        return value == null ? 0L : value;
    }

    private static List<Long> collectUserIds(FlowInstance instance, List<FlowTask> tasks) {
        return java.util.stream.Stream.concat(
                        java.util.stream.Stream.of(instance.getStarterUserId()),
                        tasks.stream().map(FlowTask::getAssigneeUserId))
                .filter(Objects::nonNull)
                .distinct()
                .toList();
    }
}
