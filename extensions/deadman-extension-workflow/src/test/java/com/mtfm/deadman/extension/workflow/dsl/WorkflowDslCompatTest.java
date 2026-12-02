package com.mtfm.deadman.extension.workflow.dsl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.json.JsonMapper;

/**
 * DSL 兼容升级单测。
 */
class WorkflowDslCompatTest {

    private final WorkflowDslCompat compat = new WorkflowDslCompat(JsonMapper.builder().build());

    @Test
    void upgradesLegacyAliasesToV1() {
        String legacy = """
                {
                  "meta": {"title":"旧画布","category":"HR","urgency":"NORMAL","defKey":"legacy"},
                  "nodes": [
                    {"code":"start","type":"START","name":"开始"},
                    {"code":"a1","type":"APPROVAL","name":"一审","assigneeType":"USER","assigneeRef":"1","decisionMode":"ALL"},
                    {"code":"end","type":"END","name":"结束"}
                  ],
                  "edges": [
                    {"from":"start","to":"a1"},
                    {"from":"a1","to":"end","default":true}
                  ]
                }
                """;
        WorkflowDsl dsl = compat.upgradeFromJson(legacy);
        assertEquals(WorkflowDslCompat.CURRENT_VERSION, dsl.meta().dslVersion());
        assertEquals("APPROVE", dsl.nodes().get(1).type());
        assertEquals("ALL", dsl.nodes().get(1).approveMode());
        assertTrue(Boolean.TRUE.equals(dsl.edges().get(1).defaultEdge()));
    }
}
