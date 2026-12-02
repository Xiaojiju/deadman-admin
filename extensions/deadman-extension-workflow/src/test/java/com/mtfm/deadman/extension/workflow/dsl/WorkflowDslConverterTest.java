package com.mtfm.deadman.extension.workflow.dsl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.mtfm.deadman.extension.workflow.config.WorkflowPluginProperties;
import com.mtfm.deadman.extension.workflow.entity.FlowDefinition;
import com.mtfm.deadman.extension.workflow.runtime.ApproveRejectConfigParser;
import com.mtfm.deadman.extension.workflow.runtime.ServiceNodeConfigParser;
import com.mtfm.deadman.extension.workflow.runtime.ServiceUrlGuard;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;

import tools.jackson.databind.json.JsonMapper;

/**
 * DSL 转换器单元测试。
 */
class WorkflowDslConverterTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final WorkflowPluginProperties properties = new WorkflowPluginProperties();
    private final WorkflowDslConverter converter = new WorkflowDslConverter(
            new WorkflowDslValidator(
                    new ServiceNodeConfigParser(jsonMapper, properties, new ServiceUrlGuard(properties)),
                    new ApproveRejectConfigParser(jsonMapper)),
            new WorkflowDslCompat(jsonMapper),
            jsonMapper);

    @Test
    void roundTripStructured() {
        WorkflowDsl dsl = new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("请假审批", "HR", "NORMAL", "leave"),
                List.of(
                        new WorkflowDsl.WorkflowDslNode("start", "START", "开始", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("mgr", "APPROVE", "主管审批", "USER", "1001", 24),
                        new WorkflowDsl.WorkflowDslNode("end", "END", "结束", null, null, null)),
                List.of(
                        new WorkflowDsl.WorkflowDslEdge("start", "mgr"),
                        new WorkflowDsl.WorkflowDslEdge("mgr", "end")));

        WorkflowDslConverter.ConvertedGraph graph = converter.toStructured(dsl, 99L);
        assertEquals(3, graph.nodes().size());
        assertEquals(2, graph.edges().size());
        assertEquals(WorkflowStatuses.NODE_APPROVE, graph.nodes().get(1).getNodeType());
        assertEquals(99L, graph.nodes().get(0).getDefinitionId());

        FlowDefinition def = FlowDefinition.builder()
                .defKey("leave")
                .title("请假审批")
                .category("HR")
                .urgency("NORMAL")
                .build();
        WorkflowDsl back = converter.toDsl(def, graph.nodes(), graph.edges());
        assertEquals("leave", back.meta().defKey());
        assertEquals(3, back.nodes().size());
        assertEquals("mgr", back.nodes().get(1).code());
        assertNotNull(converter.toJson(back));
    }
}
