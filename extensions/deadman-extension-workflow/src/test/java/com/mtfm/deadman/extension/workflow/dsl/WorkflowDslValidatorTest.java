package com.mtfm.deadman.extension.workflow.dsl;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.config.WorkflowPluginProperties;
import com.mtfm.deadman.extension.workflow.runtime.ApproveRejectConfigParser;
import com.mtfm.deadman.extension.workflow.runtime.ServiceNodeConfigParser;
import com.mtfm.deadman.extension.workflow.runtime.ServiceUrlGuard;

import tools.jackson.databind.json.JsonMapper;

/**
 * DSL 校验器单元测试。
 */
class WorkflowDslValidatorTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final WorkflowPluginProperties properties = new WorkflowPluginProperties();
    private final WorkflowDslValidator validator = new WorkflowDslValidator(
            new ServiceNodeConfigParser(jsonMapper, properties, new ServiceUrlGuard(properties)),
            new ApproveRejectConfigParser(jsonMapper));

    @Test
    void acceptsSerialApproveChain() {
        assertDoesNotThrow(() -> validator.validate(serialDsl()));
    }

    @Test
    void acceptsExclusiveGatewayWithDefault() {
        assertDoesNotThrow(() -> validator.validate(gatewayDsl()));
    }

    @Test
    void acceptsParallelJoinShape() {
        assertDoesNotThrow(() -> validator.validate(parallelDsl()));
    }

    @Test
    void acceptsInclusiveJoinShape() {
        assertDoesNotThrow(() -> validator.validate(inclusiveDsl()));
    }

    @Test
    void acceptsServiceWebhookNode() {
        assertDoesNotThrow(() -> validator.validate(serviceDsl()));
    }

    @Test
    void acceptsParallelWithServiceBranch() {
        String config = "{\"url\":\"https://example.com/hook\",\"method\":\"POST\",\"timeoutMs\":3000}";
        WorkflowDsl dsl = new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("t", "c", "NORMAL", "par_svc"),
                List.of(
                        new WorkflowDsl.WorkflowDslNode("start", "START", "开始", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("fork", "PARALLEL", "并行", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("a", "APPROVE", "审批", "USER", "1", 24),
                        new WorkflowDsl.WorkflowDslNode(
                                "hook", "SERVICE", "回调", null, null, null, null, config),
                        new WorkflowDsl.WorkflowDslNode("join", "JOIN", "汇合", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("end", "END", "结束", null, null, null)),
                List.of(
                        new WorkflowDsl.WorkflowDslEdge("start", "fork"),
                        new WorkflowDsl.WorkflowDslEdge("fork", "a"),
                        new WorkflowDsl.WorkflowDslEdge("fork", "hook"),
                        new WorkflowDsl.WorkflowDslEdge("a", "join"),
                        new WorkflowDsl.WorkflowDslEdge("hook", "join"),
                        new WorkflowDsl.WorkflowDslEdge("join", "end")));
        assertDoesNotThrow(() -> validator.validate(dsl));
    }

    @Test
    void rejectsServiceWithoutUrl() {
        WorkflowDsl dsl = new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("t", "c", "NORMAL", "k"),
                List.of(
                        new WorkflowDsl.WorkflowDslNode("start", "START", "开始", null, null, null),
                        new WorkflowDsl.WorkflowDslNode(
                                "hook", "SERVICE", "回调", null, null, null, null, "{}"),
                        new WorkflowDsl.WorkflowDslNode("end", "END", "结束", null, null, null)),
                List.of(
                        new WorkflowDsl.WorkflowDslEdge("start", "hook"),
                        new WorkflowDsl.WorkflowDslEdge("hook", "end")));
        assertThrows(BusinessException.class, () -> validator.validate(dsl));
    }

    @Test
    void rejectsInclusiveWithoutDefault() {
        WorkflowDsl dsl = new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("t", "c", "NORMAL", "k"),
                List.of(
                        new WorkflowDsl.WorkflowDslNode("start", "START", "开始", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("inc", "INCLUSIVE", "包含", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("a", "APPROVE", "A", "USER", "1", 24),
                        new WorkflowDsl.WorkflowDslNode("b", "APPROVE", "B", "USER", "2", 24),
                        new WorkflowDsl.WorkflowDslNode("join", "JOIN", "汇合", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("end", "END", "结束", null, null, null)),
                List.of(
                        new WorkflowDsl.WorkflowDslEdge("start", "inc"),
                        new WorkflowDsl.WorkflowDslEdge("inc", "a", "#form['x'] > 1", false),
                        new WorkflowDsl.WorkflowDslEdge("inc", "b", "#form['y'] > 1", false),
                        new WorkflowDsl.WorkflowDslEdge("a", "join"),
                        new WorkflowDsl.WorkflowDslEdge("b", "join"),
                        new WorkflowDsl.WorkflowDslEdge("join", "end")));
        assertThrows(BusinessException.class, () -> validator.validate(dsl));
    }

    @Test
    void rejectsParallelBranchesNotJoiningSame() {
        WorkflowDsl dsl = new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("t", "c", "NORMAL", "k"),
                List.of(
                        new WorkflowDsl.WorkflowDslNode("start", "START", "开始", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("fork", "PARALLEL", "并行", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("a", "APPROVE", "A", "USER", "1", 24),
                        new WorkflowDsl.WorkflowDslNode("b", "APPROVE", "B", "USER", "2", 24),
                        new WorkflowDsl.WorkflowDslNode("j1", "JOIN", "汇合1", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("j2", "JOIN", "汇合2", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("end", "END", "结束", null, null, null)),
                List.of(
                        new WorkflowDsl.WorkflowDslEdge("start", "fork"),
                        new WorkflowDsl.WorkflowDslEdge("fork", "a"),
                        new WorkflowDsl.WorkflowDslEdge("fork", "b"),
                        new WorkflowDsl.WorkflowDslEdge("a", "j1"),
                        new WorkflowDsl.WorkflowDslEdge("b", "j2"),
                        new WorkflowDsl.WorkflowDslEdge("j1", "end"),
                        new WorkflowDsl.WorkflowDslEdge("j2", "end")));
        assertThrows(BusinessException.class, () -> validator.validate(dsl));
    }

    @Test
    void rejectsGatewayWithoutDefault() {
        WorkflowDsl dsl = new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("t", "c", "NORMAL", "k"),
                List.of(
                        new WorkflowDsl.WorkflowDslNode("start", "START", "开始", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("g1", "GATEWAY", "网关", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("a1", "APPROVE", "A", "USER", "1", null),
                        new WorkflowDsl.WorkflowDslNode("a2", "APPROVE", "B", "USER", "2", null),
                        new WorkflowDsl.WorkflowDslNode("end", "END", "结束", null, null, null)),
                List.of(
                        new WorkflowDsl.WorkflowDslEdge("start", "g1"),
                        new WorkflowDsl.WorkflowDslEdge("g1", "a1", "#form['amount'] > 1000", false),
                        new WorkflowDsl.WorkflowDslEdge("g1", "a2", null, false),
                        new WorkflowDsl.WorkflowDslEdge("a1", "end"),
                        new WorkflowDsl.WorkflowDslEdge("a2", "end")));
        assertThrows(BusinessException.class, () -> validator.validate(dsl));
    }

    @Test
    void rejectsParallelForkFromApprove() {
        WorkflowDsl dsl = new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("t", "c", "NORMAL", "k"),
                List.of(
                        new WorkflowDsl.WorkflowDslNode("start", "START", "开始", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("a1", "APPROVE", "A", "USER", "1", 24),
                        new WorkflowDsl.WorkflowDslNode("a2", "APPROVE", "B", "USER", "2", 24),
                        new WorkflowDsl.WorkflowDslNode("end", "END", "结束", null, null, null)),
                List.of(
                        new WorkflowDsl.WorkflowDslEdge("start", "a1"),
                        new WorkflowDsl.WorkflowDslEdge("start", "a2"),
                        new WorkflowDsl.WorkflowDslEdge("a1", "end"),
                        new WorkflowDsl.WorkflowDslEdge("a2", "end")));
        assertThrows(BusinessException.class, () -> validator.validate(dsl));
    }

    @Test
    void rejectsApproveWithoutAssignee() {
        WorkflowDsl dsl = new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("t", "c", "NORMAL", "k"),
                List.of(
                        new WorkflowDsl.WorkflowDslNode("start", "START", "开始", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("a1", "APPROVE", "A", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("end", "END", "结束", null, null, null)),
                List.of(
                        new WorkflowDsl.WorkflowDslEdge("start", "a1"),
                        new WorkflowDsl.WorkflowDslEdge("a1", "end")));
        assertThrows(BusinessException.class, () -> validator.validate(dsl));
    }

    @Test
    void acceptsManagerStarterAnchor() {
        WorkflowDsl dsl = new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("t", "c", "NORMAL", "k"),
                List.of(
                        new WorkflowDsl.WorkflowDslNode("start", "START", "开始", null, null, null),
                        new WorkflowDsl.WorkflowDslNode(
                                "mgr", "APPROVE", "主管", "MANAGER", "STARTER", 24),
                        new WorkflowDsl.WorkflowDslNode("end", "END", "结束", null, null, null)),
                List.of(
                        new WorkflowDsl.WorkflowDslEdge("start", "mgr"),
                        new WorkflowDsl.WorkflowDslEdge("mgr", "end")));
        assertDoesNotThrow(() -> validator.validate(dsl));
    }

    @Test
    void rejectsManagerUnknownAnchor() {
        WorkflowDsl dsl = new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("t", "c", "NORMAL", "k"),
                List.of(
                        new WorkflowDsl.WorkflowDslNode("start", "START", "开始", null, null, null),
                        new WorkflowDsl.WorkflowDslNode(
                                "mgr", "APPROVE", "主管", "MANAGER", "OTHER", 24),
                        new WorkflowDsl.WorkflowDslNode("end", "END", "结束", null, null, null)),
                List.of(
                        new WorkflowDsl.WorkflowDslEdge("start", "mgr"),
                        new WorkflowDsl.WorkflowDslEdge("mgr", "end")));
        assertThrows(BusinessException.class, () -> validator.validate(dsl));
    }

    private static WorkflowDsl serialDsl() {
        return new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("请假审批", "HR", "NORMAL", "leave"),
                List.of(
                        new WorkflowDsl.WorkflowDslNode("start", "START", "开始", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("mgr", "APPROVE", "主管审批", "USER", "1001", 24),
                        new WorkflowDsl.WorkflowDslNode("end", "END", "结束", null, null, null)),
                List.of(
                        new WorkflowDsl.WorkflowDslEdge("start", "mgr"),
                        new WorkflowDsl.WorkflowDslEdge("mgr", "end")));
    }

    private static WorkflowDsl gatewayDsl() {
        return new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("金额分流", "FIN", "NORMAL", "amt"),
                List.of(
                        new WorkflowDsl.WorkflowDslNode("start", "START", "开始", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("pre", "APPROVE", "初审", "USER", "1", 24),
                        new WorkflowDsl.WorkflowDslNode("gw", "GATEWAY", "金额网关", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("high", "APPROVE", "高额审批", "USER", "2", 24),
                        new WorkflowDsl.WorkflowDslNode("low", "APPROVE", "低额审批", "USER", "3", 24),
                        new WorkflowDsl.WorkflowDslNode("end", "END", "结束", null, null, null)),
                List.of(
                        new WorkflowDsl.WorkflowDslEdge("start", "pre"),
                        new WorkflowDsl.WorkflowDslEdge("pre", "gw"),
                        new WorkflowDsl.WorkflowDslEdge("gw", "high", "#form['amount'] > 1000", false),
                        new WorkflowDsl.WorkflowDslEdge("gw", "low", null, true),
                        new WorkflowDsl.WorkflowDslEdge("high", "end"),
                        new WorkflowDsl.WorkflowDslEdge("low", "end")));
    }

    private static WorkflowDsl parallelDsl() {
        return new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("并行会签", "HR", "NORMAL", "par"),
                List.of(
                        new WorkflowDsl.WorkflowDslNode("start", "START", "开始", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("fork", "PARALLEL", "并行", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("a", "APPROVE", "法务", "USER", "1", 24),
                        new WorkflowDsl.WorkflowDslNode("b", "APPROVE", "财务", "USER", "2", 24),
                        new WorkflowDsl.WorkflowDslNode("join", "JOIN", "汇合", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("end", "END", "结束", null, null, null)),
                List.of(
                        new WorkflowDsl.WorkflowDslEdge("start", "fork"),
                        new WorkflowDsl.WorkflowDslEdge("fork", "a"),
                        new WorkflowDsl.WorkflowDslEdge("fork", "b"),
                        new WorkflowDsl.WorkflowDslEdge("a", "join"),
                        new WorkflowDsl.WorkflowDslEdge("b", "join"),
                        new WorkflowDsl.WorkflowDslEdge("join", "end")));
    }

    private static WorkflowDsl inclusiveDsl() {
        return new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("包含网关", "FIN", "NORMAL", "inc"),
                List.of(
                        new WorkflowDsl.WorkflowDslNode("start", "START", "开始", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("inc", "INCLUSIVE", "包含", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("legal", "APPROVE", "法务", "USER", "1", 24),
                        new WorkflowDsl.WorkflowDslNode("finance", "APPROVE", "财务", "USER", "2", 24),
                        new WorkflowDsl.WorkflowDslNode("fallback", "APPROVE", "兜底", "USER", "3", 24),
                        new WorkflowDsl.WorkflowDslNode("join", "JOIN", "汇合", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("end", "END", "结束", null, null, null)),
                List.of(
                        new WorkflowDsl.WorkflowDslEdge("start", "inc"),
                        new WorkflowDsl.WorkflowDslEdge("inc", "legal", "#form['needLegal'] == true", false),
                        new WorkflowDsl.WorkflowDslEdge("inc", "finance", "#form['needFinance'] == true", false),
                        new WorkflowDsl.WorkflowDslEdge("inc", "fallback", null, true),
                        new WorkflowDsl.WorkflowDslEdge("legal", "join"),
                        new WorkflowDsl.WorkflowDslEdge("finance", "join"),
                        new WorkflowDsl.WorkflowDslEdge("fallback", "join"),
                        new WorkflowDsl.WorkflowDslEdge("join", "end")));
    }

    @Test
    void rejectsServicePrivateHost() {
        String config = "{\"url\":\"http://127.0.0.1:8080/hook\",\"method\":\"POST\"}";
        WorkflowDsl dsl = new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("ssrf", "IT", "NORMAL", "ssrf"),
                List.of(
                        new WorkflowDsl.WorkflowDslNode("start", "START", "开始", null, null, null),
                        new WorkflowDsl.WorkflowDslNode(
                                "hook", "SERVICE", "内网", null, null, null, null, config),
                        new WorkflowDsl.WorkflowDslNode("end", "END", "结束", null, null, null)),
                List.of(
                        new WorkflowDsl.WorkflowDslEdge("start", "hook"),
                        new WorkflowDsl.WorkflowDslEdge("hook", "end")));
        assertThrows(BusinessException.class, () -> validator.validate(dsl));
    }

    @Test
    void acceptsRejectTargetsUpstreamWhitelist() {
        String config = "{\"rejectTargets\":[\"draft\",\"start\"]}";
        WorkflowDsl dsl = new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("退回白名单", "TEST", "NORMAL", "rej_ok"),
                List.of(
                        new WorkflowDsl.WorkflowDslNode("start", "START", "开始", null, null, null),
                        new WorkflowDsl.WorkflowDslNode(
                                "draft", "APPROVE", "起草", "USER", "1", 24, "SINGLE", null),
                        new WorkflowDsl.WorkflowDslNode(
                                "mgr", "APPROVE", "主管", "USER", "1", 24, "SINGLE", config),
                        new WorkflowDsl.WorkflowDslNode("end", "END", "结束", null, null, null)),
                List.of(
                        new WorkflowDsl.WorkflowDslEdge("start", "draft"),
                        new WorkflowDsl.WorkflowDslEdge("draft", "mgr"),
                        new WorkflowDsl.WorkflowDslEdge("mgr", "end")));
        assertDoesNotThrow(() -> validator.validate(dsl));
    }

    @Test
    void rejectsRejectTargetNotUpstream() {
        String config = "{\"rejectTargets\":[\"end\"]}";
        WorkflowDsl dsl = new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("退回非法", "TEST", "NORMAL", "rej_bad"),
                List.of(
                        new WorkflowDsl.WorkflowDslNode("start", "START", "开始", null, null, null),
                        new WorkflowDsl.WorkflowDslNode(
                                "mgr", "APPROVE", "主管", "USER", "1", 24, "SINGLE", config),
                        new WorkflowDsl.WorkflowDslNode("end", "END", "结束", null, null, null)),
                List.of(
                        new WorkflowDsl.WorkflowDslEdge("start", "mgr"),
                        new WorkflowDsl.WorkflowDslEdge("mgr", "end")));
        assertThrows(BusinessException.class, () -> validator.validate(dsl));
    }

    private static WorkflowDsl serviceDsl() {
        String config = "{\"url\":\"https://example.com/hook\",\"method\":\"POST\",\"timeoutMs\":3000}";
        return new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("服务回调", "IT", "NORMAL", "svc"),
                List.of(
                        new WorkflowDsl.WorkflowDslNode("start", "START", "开始", null, null, null),
                        new WorkflowDsl.WorkflowDslNode(
                                "hook", "SERVICE", "同步回调", null, null, null, null, config),
                        new WorkflowDsl.WorkflowDslNode("mgr", "APPROVE", "主管", "USER", "1", 24),
                        new WorkflowDsl.WorkflowDslNode("end", "END", "结束", null, null, null)),
                List.of(
                        new WorkflowDsl.WorkflowDslEdge("start", "hook"),
                        new WorkflowDsl.WorkflowDslEdge("hook", "mgr"),
                        new WorkflowDsl.WorkflowDslEdge("mgr", "end")));
    }
}
