package com.mtfm.deadman.extension.workflow.runtime;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.common.page.PageParam;
import com.mtfm.deadman.common.page.PageResponse;
import com.mtfm.deadman.extension.workflow.config.WorkflowPluginProperties;
import com.mtfm.deadman.extension.workflow.entity.FlowDefNode;
import com.mtfm.deadman.extension.workflow.entity.FlowInstance;
import com.mtfm.deadman.extension.workflow.entity.FlowOutbox;
import com.mtfm.deadman.extension.workflow.entity.FlowTask;
import com.mtfm.deadman.extension.workflow.entity.FlowToken;
import com.mtfm.deadman.extension.workflow.mapper.FlowOutboxMapper;
import com.mtfm.deadman.extension.workflow.mapper.FlowTokenMapper;
import com.mtfm.deadman.extension.workflow.spi.ExecutionScope;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;
import com.mtfm.deadman.extension.workflow.models.response.FlowOutboxResponse;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.json.JsonMapper;

/**
 * SERVICE 出站入队、查询与运维。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowOutboxService {

    private static final int RESPONSE_MAX = 8000;
    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([a-zA-Z0-9_.-]+)}");

    private final FlowOutboxMapper flowOutboxMapper;
    private final FlowTokenMapper flowTokenMapper;
    private final ServiceNodeConfigParser configParser;
    private final JsonMapper jsonMapper;
    private final WorkflowPluginProperties properties;
    private final WorkflowEventPublisher eventPublisher;
    private final WorkflowOutboxMetrics outboxMetrics;
    private final WorkflowTaskService workflowTaskService;

    /**
     * 为 SERVICE 节点入队；须在令牌已落到该节点之后调用（ACTIVE，随后由引擎 markWait）。
     *
     * @param instance 实例
     * @param node     SERVICE 节点
     * @param scope    执行域（取 ACTIVE tokenKey）
     * @param vars     变量（渲染请求模板）
     */
    @Transactional(rollbackFor = Exception.class)
    public void enqueue(
            FlowInstance instance, FlowDefNode node, ExecutionScope scope, Map<String, Object> vars) {
        ServiceNodeConfig config = configParser.parseForRuntime(node.getConfigJson(), node.getNodeCode());
        String tokenKey = scope.getActiveTokenKey();
        if (!StringUtils.hasText(tokenKey)) {
            FlowToken token = flowTokenMapper.selectOne(new LambdaQueryWrapper<FlowToken>()
                    .eq(FlowToken::getInstanceId, instance.getId())
                    .eq(FlowToken::getNodeCode, node.getNodeCode())
                    .in(FlowToken::getStatus, WorkflowStatuses.TOKEN_WAIT, WorkflowStatuses.TOKEN_ACTIVE)
                    .last("LIMIT 1"));
            tokenKey = token == null ? null : token.getTokenKey();
        }
        String idempotencyKey = instance.getId() + ":" + node.getNodeCode() + ":"
                + (tokenKey == null ? "" : tokenKey);
        String body = renderRequestBody(instance, node, tokenKey, idempotencyKey, config, vars);
        String normalizedToken = StringUtils.hasText(tokenKey) ? tokenKey : "";
        flowOutboxMapper.insert(FlowOutbox.builder()
                .instanceId(instance.getId())
                .tokenKey(normalizedToken)
                .nodeCode(node.getNodeCode())
                .url(config.url())
                .method(config.method())
                .requestBody(body)
                .status(WorkflowStatuses.OUTBOX_QUEUED)
                .attemptCount(0)
                .nextRetryAt(LocalDateTime.now())
                .timeoutMs(config.timeoutMs())
                .build());
    }

    /**
     * 回收超时 RUNNING，再拉取到期 QUEUED。
     *
     * @param limit 条数
     * @return 列表
     */
    public List<FlowOutbox> listDue(int limit) {
        reclaimStaleRunning();
        return flowOutboxMapper.selectList(new LambdaQueryWrapper<FlowOutbox>()
                .eq(FlowOutbox::getStatus, WorkflowStatuses.OUTBOX_QUEUED)
                .le(FlowOutbox::getNextRetryAt, LocalDateTime.now())
                .orderByAsc(FlowOutbox::getNextRetryAt)
                .orderByAsc(FlowOutbox::getId)
                .last("LIMIT " + Math.max(1, limit)));
    }

    /**
     * 按状态分页查询出站记录。
     *
     * @param status      状态（可空=全部）
     * @param instanceId  实例（可空）
     * @param query       分页
     * @return 分页 VO
     */
    public PageResponse<FlowOutboxResponse> page(String status, Long instanceId, PageParam query) {
        LambdaQueryWrapper<FlowOutbox> wrapper = new LambdaQueryWrapper<FlowOutbox>()
                .orderByDesc(FlowOutbox::getId);
        if (StringUtils.hasText(status)) {
            wrapper.eq(FlowOutbox::getStatus, status.trim().toUpperCase());
        }
        if (instanceId != null) {
            wrapper.eq(FlowOutbox::getInstanceId, instanceId);
        }
        Page<FlowOutbox> page = flowOutboxMapper.selectPage(
                new Page<>(query.resolvedCurrent(), query.resolvedSize()), wrapper);
        List<FlowOutboxResponse> records = page.getRecords().stream().map(this::toResponse).toList();
        return PageResponse.of(records, page.getTotal(), query);
    }

    /**
     * 将超时 RUNNING 重置为 QUEUED（进程崩溃在发送中）。
     *
     * @return 回收条数
     */
    @Transactional(rollbackFor = Exception.class)
    public int reclaimStaleRunning() {
        int timeoutSec = Math.max(1, properties.getService().getOutboxRunningTimeoutSeconds());
        LocalDateTime deadline = LocalDateTime.now().minusSeconds(timeoutSec);
        int n = flowOutboxMapper.reclaimStaleRunning(deadline);
        if (n > 0) {
            log.warn("回收超时 RUNNING 出站 {} 条, deadline={}", n, deadline);
        }
        return n;
    }

    /**
     * CAS 认领一条 QUEUED → RUNNING。
     *
     * @param outboxId ID
     * @return 认领后的记录；不可认领时 null
     */
    @Transactional(rollbackFor = Exception.class)
    public FlowOutbox claim(Long outboxId) {
        int claimed = flowOutboxMapper.claimQueued(outboxId);
        if (claimed == 0) {
            return null;
        }
        return flowOutboxMapper.selectById(outboxId);
    }

    /**
     * CAS：RUNNING → SUCCEEDED（与唤醒同事务调用）。
     *
     * @param outboxId     ID
     * @param responseBody 响应
     * @return true 本线程抢到成功落库
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean markSucceededIfRunning(Long outboxId, String responseBody) {
        return flowOutboxMapper.markSucceededIfRunning(outboxId, responseBody) > 0;
    }

    /**
     * 标记失败或重新入队；永久失败时触发告警事件。仅 RUNNING + attempt fencing，避免盖掉 CANCELLED/SUCCEEDED。
     *
     * @param outboxId ID
     * @param error    错误
     * @param instance 实例（可空，用于事件）
     * @param node     节点（可空）
     * @return true 已永久失败
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean markFailedOrRetry(Long outboxId, String error, FlowInstance instance, FlowDefNode node) {
        FlowOutbox outbox = flowOutboxMapper.selectById(outboxId);
        if (outbox == null) {
            return false;
        }
        if (!WorkflowStatuses.OUTBOX_RUNNING.equals(outbox.getStatus())) {
            return WorkflowStatuses.OUTBOX_FAILED.equals(outbox.getStatus());
        }
        int max = Math.max(1, properties.getService().getOutboxMaxAttempts());
        int attempt = outbox.getAttemptCount() == null ? 1 : outbox.getAttemptCount();
        if (attempt >= max) {
            int cas = flowOutboxMapper.markFailedOrRetryIfRunning(
                    outboxId, WorkflowStatuses.OUTBOX_FAILED, error, null, attempt);
            if (cas > 0) {
                outboxMetrics.incrementFailed();
                fireServiceFailed(instance, node, error);
                return true;
            }
            return false;
        }
        LocalDateTime nextRetry = LocalDateTime.now()
                .plusSeconds(Math.max(1, properties.getService().getOutboxRetrySeconds()));
        flowOutboxMapper.markFailedOrRetryIfRunning(
                outboxId, WorkflowStatuses.OUTBOX_QUEUED, error, nextRetry, attempt);
        return false;
    }

    /**
     * 永久失败并告警（CAS：仅 RUNNING → FAILED）。
     *
     * @param outboxId ID
     * @param error    错误
     * @param instance 实例
     * @param node     节点
     */
    @Transactional(rollbackFor = Exception.class)
    public void markFailed(Long outboxId, String error, FlowInstance instance, FlowDefNode node) {
        FlowOutbox outbox = flowOutboxMapper.selectById(outboxId);
        if (outbox == null) {
            return;
        }
        int attempt = outbox.getAttemptCount() == null ? 0 : outbox.getAttemptCount();
        int cas = flowOutboxMapper.markFailedOrRetryIfRunning(
                outboxId, WorkflowStatuses.OUTBOX_FAILED, error, null, attempt);
        if (cas == 0) {
            return;
        }
        outboxMetrics.incrementFailed();
        fireServiceFailed(instance, node, error);
    }

    /**
     * 驳回/退回：作废 QUEUED/FAILED/RUNNING 出站。
     *
     * @param instanceId 实例
     * @param reason     原因
     * @return 作废条数
     */
    @Transactional(rollbackFor = Exception.class)
    public int cancelOpenForInstance(Long instanceId, String reason) {
        int open = flowOutboxMapper.cancelOpenByInstance(instanceId, reason);
        int running = flowOutboxMapper.cancelRunningByInstance(instanceId, reason);
        return open + running;
    }

    /**
     * 出站是否仍绑定有效 WAIT 令牌（HTTP 前/后二次确认）。
     *
     * @param outbox 出站
     * @return true 仍可唤醒
     */
    public boolean hasWaitToken(FlowOutbox outbox) {
        if (outbox == null || !StringUtils.hasText(outbox.getTokenKey())) {
            return false;
        }
        Long count = flowTokenMapper.selectCount(new LambdaQueryWrapper<FlowToken>()
                .eq(FlowToken::getInstanceId, outbox.getInstanceId())
                .eq(FlowToken::getNodeCode, outbox.getNodeCode())
                .eq(FlowToken::getTokenKey, outbox.getTokenKey())
                .eq(FlowToken::getStatus, WorkflowStatuses.TOKEN_WAIT));
        return count != null && count > 0;
    }

    /**
     * FAILED → QUEUED 立即重投。
     *
     * @param outboxId ID
     * @return 出站记录
     */
    @Transactional(rollbackFor = Exception.class)
    public FlowOutbox requeueFailed(Long outboxId) {
        FlowOutbox outbox = requireOutbox(outboxId);
        if (!WorkflowStatuses.OUTBOX_FAILED.equals(outbox.getStatus())) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_OUTBOX_INVALID,
                    "result.WORKFLOW_OUTBOX_INVALID",
                    "出站状态不可操作：仅 FAILED 可重投",
                    "仅 FAILED 可重投");
        }
        outbox.setStatus(WorkflowStatuses.OUTBOX_QUEUED);
        outbox.setNextRetryAt(LocalDateTime.now());
        outbox.setLastError(null);
        outbox.setAttemptCount(0);
        flowOutboxMapper.updateById(outbox);
        return outbox;
    }

    /**
     * FAILED/QUEUED → SKIPPED（CAS），并写入系统审计任务。
     *
     * @param outboxId   ID
     * @param operatorId 操作人
     * @param reason     跳过原因
     * @param nodeName   节点名称快照
     * @return 出站记录
     */
    @Transactional(rollbackFor = Exception.class)
    public FlowOutbox skipWithAudit(Long outboxId, Long operatorId, String reason, String nodeName) {
        FlowOutbox outbox = requireOutbox(outboxId);
        String audit = "SKIPPED by " + operatorId + ": " + reason;
        String responseBody = truncateResponse("{\"skipped\":true,\"reason\":"
                + quoteJson(reason) + ",\"by\":" + operatorId + "}");
        int cas = flowOutboxMapper.markSkippedIfFailed(outboxId, audit, responseBody);
        if (cas == 0) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_OUTBOX_INVALID,
                    "result.WORKFLOW_OUTBOX_INVALID",
                    "出站状态不可操作：仅 FAILED 可跳过",
                    "仅 FAILED 可跳过");
        }
        outbox.setStatus(WorkflowStatuses.OUTBOX_SKIPPED);
        outbox.setLastError(audit);
        outbox.setResponseBody(responseBody);
        workflowTaskService.insert(FlowTask.builder()
                .instanceId(outbox.getInstanceId())
                .nodeCode(outbox.getNodeCode())
                .nodeName(StringUtils.hasText(nodeName) ? nodeName : outbox.getNodeCode())
                .assigneeUserId(operatorId)
                .taskKind(WorkflowStatuses.TASK_KIND_SYSTEM)
                .status(WorkflowStatuses.TASK_SKIPPED)
                .commentText("跳过出站：" + reason)
                .completedAt(LocalDateTime.now())
                .build());
        return outbox;
    }

    /**
     * 按 ID 读取。
     *
     * @param outboxId ID
     * @return 实体
     */
    public FlowOutbox requireOutbox(Long outboxId) {
        FlowOutbox outbox = flowOutboxMapper.selectById(outboxId);
        if (outbox == null) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_OUTBOX_NOT_FOUND,
                    "result.WORKFLOW_OUTBOX_NOT_FOUND",
                    "出站记录不存在");
        }
        return outbox;
    }

    /**
     * 截断响应体便于落库。
     *
     * @param body 原始响应
     * @return 截断后
     */
    public static String truncateResponse(String body) {
        if (body == null) {
            return null;
        }
        if (body.length() <= RESPONSE_MAX) {
            return body;
        }
        return body.substring(0, RESPONSE_MAX);
    }

    private String renderRequestBody(
            FlowInstance instance,
            FlowDefNode node,
            String tokenKey,
            String idempotencyKey,
            ServiceNodeConfig config,
            Map<String, Object> vars) {
        try {
            Map<String, Object> safeVars = vars == null ? Map.of() : vars;
            List<String> shareVars = config.shareVars() == null ? List.of() : config.shareVars();
            if (config.request() != null && !config.request().isEmpty()) {
                Object rendered = renderTemplate(config.request(), safeVars, shareVars, true);
                return jsonMapper.writeValueAsString(rendered);
            }
            // 默认信封仅路由必需字段；业务变量须在 shareVars 显式声明
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("instanceId", instance.getId());
            payload.put("bizNo", instance.getBizNo());
            payload.put("defKey", instance.getDefKey());
            payload.put("nodeCode", node.getNodeCode());
            payload.put("idempotencyKey", idempotencyKey);
            if (!shareVars.isEmpty()) {
                Map<String, Object> picked = new LinkedHashMap<>();
                for (String key : shareVars) {
                    picked.put(key, resolveVarPath(safeVars, key));
                }
                payload.put("vars", picked);
            }
            return jsonMapper.writeValueAsString(payload);
        } catch (RuntimeException ex) {
            throw new IllegalStateException("SERVICE 出站载荷序列化失败: " + node.getNodeCode(), ex);
        }
    }

    private Object renderTemplate(
            Object template, Map<String, Object> vars, List<String> shareVars, boolean enforceShare) {
        if (template instanceof String raw) {
            return replacePlaceholders(raw, vars, shareVars, enforceShare);
        }
        if (template instanceof Map<?, ?> map) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (entry.getKey() instanceof String key) {
                    out.put(key, renderTemplate(entry.getValue(), vars, shareVars, enforceShare));
                }
            }
            return out;
        }
        if (template instanceof List<?> list) {
            return list.stream()
                    .map(item -> renderTemplate(item, vars, shareVars, enforceShare))
                    .toList();
        }
        return template;
    }

    /**
     * 占位符替换：整段仅为 {@code ${key}} 时保留原类型，混排时字符串化。
     * request 模板仅允许 shareVars 声明的键。
     */
    private Object replacePlaceholders(
            String template, Map<String, Object> vars, List<String> shareVars, boolean enforceShare) {
        Matcher whole = PLACEHOLDER.matcher(template);
        if (whole.matches()) {
            String key = whole.group(1);
            assertShareAllowed(key, shareVars, enforceShare);
            return resolveVarPath(vars, key);
        }
        Matcher matcher = PLACEHOLDER.matcher(template);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String key = matcher.group(1);
            assertShareAllowed(key, shareVars, enforceShare);
            Object value = resolveVarPath(vars, key);
            String replacement = value == null ? "" : stringifyForTemplate(value);
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private static void assertShareAllowed(String path, List<String> shareVars, boolean enforceShare) {
        if (!enforceShare) {
            return;
        }
        String leaf = shareLeaf(path);
        if (shareVars == null || shareVars.isEmpty() || !shareVars.contains(leaf)) {
            throw new IllegalArgumentException("request 占位符未在 shareVars 声明: " + path);
        }
    }

    private static String shareLeaf(String path) {
        if (!StringUtils.hasText(path)) {
            return path;
        }
        String[] parts = path.split("\\.");
        if (parts.length >= 2
                && (WorkflowStatuses.VAR_NS_FORM.equals(parts[0])
                        || WorkflowStatuses.VAR_NS_VARS.equals(parts[0])
                        || WorkflowStatuses.VAR_NS_NODES.equals(parts[0]))) {
            return parts[1];
        }
        return parts[0];
    }

    /**
     * 在命名空间根上解析：优先显式 form./vars./nodes.；否则 form → vars → nodes。
     */
    private Object resolveVarPath(Map<String, Object> vars, String path) {
        if (!StringUtils.hasText(path)) {
            return null;
        }
        if (path.contains(".")) {
            String[] parts = path.split("\\.", 2);
            if (WorkflowStatuses.VAR_NS_FORM.equals(parts[0])
                    || WorkflowStatuses.VAR_NS_VARS.equals(parts[0])
                    || WorkflowStatuses.VAR_NS_NODES.equals(parts[0])) {
                return dig(vars.get(parts[0]), parts.length > 1 ? parts[1] : null);
            }
        }
        Object fromForm = dig(vars.get(WorkflowStatuses.VAR_NS_FORM), path);
        if (fromForm != null || containsPath(vars.get(WorkflowStatuses.VAR_NS_FORM), path)) {
            return fromForm;
        }
        Object fromVars = dig(vars.get(WorkflowStatuses.VAR_NS_VARS), path);
        if (fromVars != null || containsPath(vars.get(WorkflowStatuses.VAR_NS_VARS), path)) {
            return fromVars;
        }
        return dig(vars.get(WorkflowStatuses.VAR_NS_NODES), path);
    }

    private static boolean containsPath(Object root, String path) {
        if (!(root instanceof Map<?, ?> map) || !StringUtils.hasText(path)) {
            return false;
        }
        if (!path.contains(".")) {
            return map.containsKey(path);
        }
        Object current = root;
        for (String segment : path.split("\\.")) {
            if (!(current instanceof Map<?, ?> m) || !m.containsKey(segment)) {
                return false;
            }
            current = m.get(segment);
        }
        return true;
    }

    private static Object dig(Object root, String path) {
        if (root == null) {
            return null;
        }
        if (!StringUtils.hasText(path)) {
            return root;
        }
        Object current = root;
        for (String segment : path.split("\\.")) {
            if (!(current instanceof Map<?, ?> map)) {
                return null;
            }
            current = map.get(segment);
        }
        return current;
    }

    private String stringifyForTemplate(Object value) {
        if (value instanceof String str) {
            return str;
        }
        if (value instanceof Number || value instanceof Boolean) {
            return String.valueOf(value);
        }
        try {
            return jsonMapper.writeValueAsString(value);
        } catch (RuntimeException ex) {
            return String.valueOf(value);
        }
    }

    private void fireServiceFailed(FlowInstance instance, FlowDefNode node, String error) {
        if (instance == null) {
            return;
        }
        eventPublisher.serviceFailed(instance, node, error);
    }

    /**
     * 实体转 VO。
     *
     * @param outbox 实体
     * @return VO
     */
    public FlowOutboxResponse toResponse(FlowOutbox outbox) {
        return new FlowOutboxResponse(
                outbox.getId(),
                outbox.getInstanceId(),
                outbox.getNodeCode(),
                outbox.getUrl(),
                outbox.getMethod(),
                outbox.getStatus(),
                outbox.getAttemptCount(),
                outbox.getNextRetryAt(),
                outbox.getLastError(),
                outbox.getResponseBody(),
                outbox.getTimeoutMs(),
                outbox.getCreateTime(),
                outbox.getUpdateTime());
    }

    private static String quoteJson(String value) {
        if (value == null) {
            return "null";
        }
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
