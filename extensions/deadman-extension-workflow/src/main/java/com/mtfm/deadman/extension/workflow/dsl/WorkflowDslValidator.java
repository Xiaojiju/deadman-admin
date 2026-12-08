package com.mtfm.deadman.extension.workflow.dsl;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.runtime.ApproveRejectConfigParser;
import com.mtfm.deadman.extension.workflow.runtime.ServiceNodeConfigParser;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;

import lombok.RequiredArgsConstructor;

/**
 * 流程 DSL 语意校验（串行、互斥 GATEWAY、包含 INCLUSIVE、并行 PARALLEL/JOIN、SERVICE、退回白名单）。
 */
@Component
@RequiredArgsConstructor
public class WorkflowDslValidator {

    private final ServiceNodeConfigParser serviceNodeConfigParser;
    private final ApproveRejectConfigParser approveRejectConfigParser;

    private static final Set<String> ALLOWED_TYPES = Set.of(
            WorkflowStatuses.NODE_START,
            WorkflowStatuses.NODE_APPROVE,
            WorkflowStatuses.NODE_GATEWAY,
            WorkflowStatuses.NODE_PARALLEL,
            WorkflowStatuses.NODE_INCLUSIVE,
            WorkflowStatuses.NODE_JOIN,
            WorkflowStatuses.NODE_SERVICE,
            WorkflowStatuses.NODE_CC,
            WorkflowStatuses.NODE_END);

    private static final Set<String> ALLOWED_ASSIGNEE = Set.of(
            WorkflowStatuses.ASSIGNEE_USER, WorkflowStatuses.ASSIGNEE_ROLE, WorkflowStatuses.ASSIGNEE_MANAGER);

    private static final Set<String> ALLOWED_APPROVE_MODES = Set.of(
            WorkflowStatuses.APPROVE_MODE_SINGLE,
            WorkflowStatuses.APPROVE_MODE_ALL,
            WorkflowStatuses.APPROVE_MODE_ANY);

    /**
     * 校验 DSL；不合法时抛出业务异常。
     *
     * @param dsl 画布 DSL
     */
    public void validate(WorkflowDsl dsl) {
        if (dsl == null || dsl.meta() == null) {
            throw dslInvalid("DSL 或 meta 不能为空");
        }
        if (!StringUtils.hasText(dsl.meta().title())) {
            throw dslInvalid("标题不能为空");
        }
        if (dsl.nodes() == null || dsl.nodes().isEmpty()) {
            throw dslInvalid("节点列表不能为空");
        }
        if (dsl.edges() == null || dsl.edges().isEmpty()) {
            throw dslInvalid("连线列表不能为空");
        }

        Map<String, WorkflowDsl.WorkflowDslNode> byCode = new HashMap<>();
        int startCount = 0;
        int endCount = 0;
        for (WorkflowDsl.WorkflowDslNode node : dsl.nodes()) {
            if (node == null || !StringUtils.hasText(node.code()) || !StringUtils.hasText(node.type())) {
                throw dslInvalid("节点 code/type 不能为空");
            }
            String type = node.type().trim().toUpperCase(Locale.ROOT);
            if (!ALLOWED_TYPES.contains(type)) {
                throw dslInvalid("不支持的节点类型: " + node.type());
            }
            if (byCode.put(node.code(), node) != null) {
                throw dslInvalid("节点编码重复: " + node.code());
            }
            if (WorkflowStatuses.NODE_START.equals(type)) {
                startCount++;
            } else if (WorkflowStatuses.NODE_END.equals(type)) {
                endCount++;
            } else if (WorkflowStatuses.NODE_APPROVE.equals(type)) {
                validateApprove(node);
            } else if (WorkflowStatuses.NODE_CC.equals(type)) {
                validateCc(node);
            } else if (WorkflowStatuses.NODE_SERVICE.equals(type)) {
                validateService(node);
            } else if (WorkflowStatuses.NODE_GATEWAY.equals(type)
                    || WorkflowStatuses.NODE_PARALLEL.equals(type)
                    || WorkflowStatuses.NODE_INCLUSIVE.equals(type)
                    || WorkflowStatuses.NODE_JOIN.equals(type)) {
                if (StringUtils.hasText(node.assigneeType()) || StringUtils.hasText(node.assigneeRef())) {
                    throw dslInvalid(type + " 节点不应配置审批人: " + node.code());
                }
            }
        }
        if (startCount != 1) {
            throw dslInvalid("必须恰好 1 个 START 节点");
        }
        if (endCount != 1) {
            throw dslInvalid("必须恰好 1 个 END 节点");
        }

        Map<String, List<WorkflowDsl.WorkflowDslEdge>> outEdges = new HashMap<>();
        Map<String, List<WorkflowDsl.WorkflowDslEdge>> inEdges = new HashMap<>();
        Map<String, Integer> inDegree = new HashMap<>();
        for (String code : byCode.keySet()) {
            outEdges.put(code, new ArrayList<>());
            inEdges.put(code, new ArrayList<>());
            inDegree.put(code, 0);
        }
        for (WorkflowDsl.WorkflowDslEdge edge : dsl.edges()) {
            if (edge == null || !StringUtils.hasText(edge.from()) || !StringUtils.hasText(edge.to())) {
                throw dslInvalid("连线 from/to 不能为空");
            }
            if (!byCode.containsKey(edge.from()) || !byCode.containsKey(edge.to())) {
                throw dslInvalid("连线引用了不存在的节点: " + edge.from() + " -> " + edge.to());
            }
            if (edge.from().equals(edge.to())) {
                throw dslInvalid("不允许自环: " + edge.from());
            }
            outEdges.get(edge.from()).add(edge);
            inEdges.get(edge.to()).add(edge);
            inDegree.merge(edge.to(), 1, Integer::sum);
        }

        String startCode = byCode.values().stream()
                .filter(n -> WorkflowStatuses.NODE_START.equals(n.type().trim().toUpperCase(Locale.ROOT)))
                .map(WorkflowDsl.WorkflowDslNode::code)
                .findFirst()
                .orElseThrow();
        String endCode = byCode.values().stream()
                .filter(n -> WorkflowStatuses.NODE_END.equals(n.type().trim().toUpperCase(Locale.ROOT)))
                .map(WorkflowDsl.WorkflowDslNode::code)
                .findFirst()
                .orElseThrow();

        if (inDegree.getOrDefault(startCode, 0) != 0) {
            throw dslInvalid("START 节点不能有入边");
        }
        if (!outEdges.get(endCode).isEmpty()) {
            throw dslInvalid("END 节点不能有出边");
        }

        for (Map.Entry<String, List<WorkflowDsl.WorkflowDslEdge>> entry : outEdges.entrySet()) {
            String code = entry.getKey();
            List<WorkflowDsl.WorkflowDslEdge> outs = entry.getValue();
            String type = byCode.get(code).type().trim().toUpperCase(Locale.ROOT);
            if (WorkflowStatuses.NODE_GATEWAY.equals(type)) {
                if (outs.size() < 2) {
                    throw dslInvalid("GATEWAY 至少需要 2 条出边: " + code);
                }
                long defaults = outs.stream().filter(e -> Boolean.TRUE.equals(e.defaultEdge())).count();
                if (defaults != 1) {
                    throw dslInvalid("GATEWAY 必须恰好 1 条默认边: " + code);
                }
            } else if (WorkflowStatuses.NODE_INCLUSIVE.equals(type)) {
                if (outs.size() < 2) {
                    throw dslInvalid("INCLUSIVE 至少需要 2 条出边: " + code);
                }
                long defaults = outs.stream().filter(e -> Boolean.TRUE.equals(e.defaultEdge())).count();
                if (defaults != 1) {
                    throw dslInvalid("INCLUSIVE 必须恰好 1 条默认边: " + code);
                }
                for (WorkflowDsl.WorkflowDslEdge edge : outs) {
                    String targetType = byCode.get(edge.to()).type().trim().toUpperCase(Locale.ROOT);
                    if (!isForkBranchType(targetType)) {
                        throw dslInvalid(
                                "INCLUSIVE 出边目标必须是 APPROVE 或 SERVICE: " + code + " -> " + edge.to());
                    }
                    if (!Boolean.TRUE.equals(edge.defaultEdge()) && !StringUtils.hasText(edge.conditionExpr())) {
                        throw dslInvalid("INCLUSIVE 非默认出边须配置条件: " + code + " -> " + edge.to());
                    }
                }
                validateParallelJoinShape(code, outs, outEdges, byCode);
            } else if (WorkflowStatuses.NODE_PARALLEL.equals(type)) {
                if (outs.size() < 2) {
                    throw dslInvalid("PARALLEL 至少需要 2 条出边: " + code);
                }
                for (WorkflowDsl.WorkflowDslEdge edge : outs) {
                    if (Boolean.TRUE.equals(edge.defaultEdge()) || StringUtils.hasText(edge.conditionExpr())) {
                        throw dslInvalid("PARALLEL 出边不应配置条件/默认标记: " + code);
                    }
                    String targetType = byCode.get(edge.to()).type().trim().toUpperCase(Locale.ROOT);
                    if (!isForkBranchType(targetType)) {
                        throw dslInvalid(
                                "PARALLEL 出边目标必须是 APPROVE 或 SERVICE: " + code + " -> " + edge.to());
                    }
                }
                validateParallelJoinShape(code, outs, outEdges, byCode);
            } else if (WorkflowStatuses.NODE_JOIN.equals(type)) {
                if (outs.size() != 1) {
                    throw dslInvalid("JOIN 出度必须为 1: " + code);
                }
                if (inEdges.get(code).size() < 2) {
                    throw dslInvalid("JOIN 至少需要 2 条入边: " + code);
                }
                WorkflowDsl.WorkflowDslEdge only = outs.getFirst();
                if (Boolean.TRUE.equals(only.defaultEdge()) || StringUtils.hasText(only.conditionExpr())) {
                    throw dslInvalid("JOIN 出边不应配置条件/默认标记: " + code);
                }
            } else if (!WorkflowStatuses.NODE_END.equals(type)) {
                if (outs.size() != 1) {
                    throw dslInvalid("节点出度必须为 1: " + code);
                }
                WorkflowDsl.WorkflowDslEdge only = outs.getFirst();
                if (Boolean.TRUE.equals(only.defaultEdge()) || StringUtils.hasText(only.conditionExpr())) {
                    throw dslInvalid("非 GATEWAY/INCLUSIVE 出边不应配置条件/默认标记: " + code);
                }
            }
        }

        // DAG 可达：从 START BFS 覆盖全部节点，且能到达 END
        Set<String> visited = new HashSet<>();
        ArrayDeque<String> queue = new ArrayDeque<>();
        queue.add(startCode);
        while (!queue.isEmpty()) {
            String cur = queue.removeFirst();
            if (!visited.add(cur)) {
                continue;
            }
            for (WorkflowDsl.WorkflowDslEdge edge : outEdges.get(cur)) {
                queue.add(edge.to());
            }
        }
        if (!visited.contains(endCode)) {
            throw dslInvalid("从 START 无法到达 END");
        }
        if (visited.size() != byCode.size()) {
            throw dslInvalid("存在未接入主图的节点");
        }

        // 简单环检测：拓扑排序
        Map<String, Integer> indeg = new HashMap<>(inDegree);
        ArrayDeque<String> topo = new ArrayDeque<>();
        for (String code : byCode.keySet()) {
            if (indeg.getOrDefault(code, 0) == 0) {
                topo.add(code);
            }
        }
        int seen = 0;
        while (!topo.isEmpty()) {
            String cur = topo.removeFirst();
            seen++;
            for (WorkflowDsl.WorkflowDslEdge edge : outEdges.get(cur)) {
                int next = indeg.merge(edge.to(), -1, Integer::sum);
                if (next == 0) {
                    topo.add(edge.to());
                }
            }
        }
        if (seen != byCode.size()) {
            throw dslInvalid("存在环路");
        }

        // 退回白名单：不引入正向环；目标须为上游可达祖先（含 START）
        validateRejectWhitelists(byCode, outEdges, startCode);
    }

    /**
     * 校验 APPROVE.rejectTargets：目标存在、非 END，且当前节点可从目标沿正向边到达。
     */
    private void validateRejectWhitelists(
            Map<String, WorkflowDsl.WorkflowDslNode> byCode,
            Map<String, List<WorkflowDsl.WorkflowDslEdge>> outEdges,
            String startCode) {
        for (WorkflowDsl.WorkflowDslNode node : byCode.values()) {
            String type = node.type().trim().toUpperCase(Locale.ROOT);
            if (!WorkflowStatuses.NODE_APPROVE.equals(type)) {
                continue;
            }
            List<String> targets =
                    approveRejectConfigParser.parseRejectTargets(node.config(), node.code(), true);
            if (targets.isEmpty()) {
                continue;
            }
            for (String target : targets) {
                WorkflowDsl.WorkflowDslNode targetNode = byCode.get(target);
                if (targetNode == null) {
                    throw dslInvalid("rejectTargets 引用不存在节点: " + node.code() + " -> " + target);
                }
                String targetType = targetNode.type().trim().toUpperCase(Locale.ROOT);
                if (WorkflowStatuses.NODE_END.equals(targetType)) {
                    throw dslInvalid("rejectTargets 不可指向 END: " + node.code() + " -> " + target);
                }
                if (target.equals(node.code())) {
                    throw dslInvalid("rejectTargets 不可指向自身: " + node.code());
                }
                if (!isReachable(startCode, target, outEdges)) {
                    throw dslInvalid("rejectTargets 目标须从 START 可达: " + target);
                }
                if (!isReachable(target, node.code(), outEdges)) {
                    throw dslInvalid(
                            "rejectTargets 目标须为上游祖先（环白名单）: " + node.code() + " -> " + target);
                }
            }
        }
    }

    /**
     * 正向边 BFS：from 是否可达 to。
     */
    private static boolean isReachable(
            String from, String to, Map<String, List<WorkflowDsl.WorkflowDslEdge>> outEdges) {
        if (from.equals(to)) {
            return true;
        }
        Set<String> visited = new HashSet<>();
        ArrayDeque<String> queue = new ArrayDeque<>();
        queue.add(from);
        while (!queue.isEmpty()) {
            String cur = queue.removeFirst();
            if (!visited.add(cur)) {
                continue;
            }
            for (WorkflowDsl.WorkflowDslEdge edge : outEdges.getOrDefault(cur, List.of())) {
                if (to.equals(edge.to())) {
                    return true;
                }
                queue.add(edge.to());
            }
        }
        return false;
    }

    /**
     * 分叉分支允许的节点类型：人工审批或异步服务。
     */
    private static boolean isForkBranchType(String nodeType) {
        return WorkflowStatuses.NODE_APPROVE.equals(nodeType)
                || WorkflowStatuses.NODE_SERVICE.equals(nodeType);
    }

    /**
     * 受限并行形状：各分支 APPROVE/SERVICE 恰好一出边，且汇到同一 JOIN。
     */
    private void validateParallelJoinShape(
            String parallelCode,
            List<WorkflowDsl.WorkflowDslEdge> outs,
            Map<String, List<WorkflowDsl.WorkflowDslEdge>> outEdges,
            Map<String, WorkflowDsl.WorkflowDslNode> byCode) {
        String joinCode = null;
        for (WorkflowDsl.WorkflowDslEdge out : outs) {
            List<WorkflowDsl.WorkflowDslEdge> branchOuts = outEdges.get(out.to());
            if (branchOuts.size() != 1) {
                throw dslInvalid("并行分支出度必须为 1: " + out.to());
            }
            String next = branchOuts.getFirst().to();
            String nextType = byCode.get(next).type().trim().toUpperCase(Locale.ROOT);
            if (!WorkflowStatuses.NODE_JOIN.equals(nextType)) {
                throw dslInvalid("并行分支必须汇合到 JOIN: " + out.to() + " -> " + next);
            }
            if (joinCode == null) {
                joinCode = next;
            } else if (!joinCode.equals(next)) {
                throw dslInvalid("PARALLEL 各分支必须汇合到同一 JOIN: " + parallelCode);
            }
        }
    }

    /**
     * SERVICE：无审批人，须合法 Webhook 配置。
     */
    private void validateService(WorkflowDsl.WorkflowDslNode node) {
        if (StringUtils.hasText(node.assigneeType()) || StringUtils.hasText(node.assigneeRef())) {
            throw dslInvalid("SERVICE 节点不应配置审批人: " + node.code());
        }
        if (StringUtils.hasText(node.approveMode())) {
            throw dslInvalid("SERVICE 节点不应配置 approveMode: " + node.code());
        }
        serviceNodeConfigParser.parseForDsl(node.config(), node.code());
    }

    /**
     * 抄送节点：须指定 USER/ROLE 抄送对象，不阻塞推进。
     */
    private void validateCc(WorkflowDsl.WorkflowDslNode node) {
        if (!StringUtils.hasText(node.assigneeType())) {
            throw dslInvalid("CC 节点必须指定 assigneeType: " + node.code());
        }
        String type = node.assigneeType().trim().toUpperCase(Locale.ROOT);
        if (!WorkflowStatuses.ASSIGNEE_USER.equals(type) && !WorkflowStatuses.ASSIGNEE_ROLE.equals(type)) {
            throw dslInvalid("CC 节点 assigneeType 仅支持 USER/ROLE: " + node.code());
        }
        if (!StringUtils.hasText(node.assigneeRef())) {
            throw dslInvalid("CC 节点必须指定 assigneeRef: " + node.code());
        }
        if (StringUtils.hasText(node.approveMode())) {
            throw dslInvalid("CC 节点不应配置 approveMode: " + node.code());
        }
    }

    private void validateApprove(WorkflowDsl.WorkflowDslNode node) {
        if (!StringUtils.hasText(node.assigneeType())) {
            throw dslInvalid("APPROVE 节点必须指定 assigneeType: " + node.code());
        }
        String type = node.assigneeType().trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_ASSIGNEE.contains(type)) {
            throw dslInvalid("不支持的审批人类型: " + node.assigneeType());
        }
        if (WorkflowStatuses.ASSIGNEE_MANAGER.equals(type)) {
            if (StringUtils.hasText(node.assigneeRef())) {
                String ref = node.assigneeRef().trim().toUpperCase(Locale.ROOT);
                if (!WorkflowStatuses.MANAGER_REF_STARTER.equals(ref)) {
                    throw dslInvalid("MANAGER 的 assigneeRef 仅支持 STARTER: " + node.code());
                }
            }
        } else if (!StringUtils.hasText(node.assigneeRef())) {
            throw dslInvalid("APPROVE 节点必须指定 assigneeRef: " + node.code());
        }
        if (node.slaHours() != null && node.slaHours() < 0) {
            throw dslInvalid("slaHours 不能为负数: " + node.code());
        }
        String mode = StringUtils.hasText(node.approveMode())
                ? node.approveMode().trim().toUpperCase(Locale.ROOT)
                : WorkflowStatuses.APPROVE_MODE_SINGLE;
        if (!ALLOWED_APPROVE_MODES.contains(mode)) {
            throw dslInvalid("不支持的办理策略: " + node.approveMode());
        }
        if (WorkflowStatuses.APPROVE_MODE_SINGLE.equals(mode)
                && WorkflowStatuses.ASSIGNEE_USER.equals(type)
                && StringUtils.hasText(node.assigneeRef())) {
            long userCount = java.util.Arrays.stream(node.assigneeRef().split(","))
                    .map(String::trim)
                    .filter(StringUtils::hasText)
                    .count();
            if (userCount > 1) {
                throw dslInvalid("SINGLE 办理策略不可配置多名 USER，请改用 ALL/ANY: " + node.code());
            }
        }
    }

    private static BusinessException dslInvalid(String detail) {
        return new BusinessException(
                WorkflowErrorCodes.WORKFLOW_DSL_INVALID,
                "result.WORKFLOW_DSL_INVALID",
                "流程 DSL 校验失败：" + detail,
                detail);
    }
}
