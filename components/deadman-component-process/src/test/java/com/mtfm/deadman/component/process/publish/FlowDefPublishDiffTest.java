package com.mtfm.deadman.component.process.publish;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.mtfm.deadman.extension.workflow.entity.FlowDefNode;
import com.mtfm.deadman.extension.workflow.entity.FlowDefinition;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;

/**
 * 发布语义 diff 单测。
 */
class FlowDefPublishDiffTest {

    @Test
    void detectsAssigneeAndModeChange() {
        FlowDefinition prev = FlowDefinition.builder()
                .defKey("k")
                .version(1)
                .title("t")
                .build();
        FlowDefinition next = FlowDefinition.builder()
                .defKey("k")
                .version(2)
                .title("t2")
                .build();
        List<FlowDefNode> before = List.of(FlowDefNode.builder()
                .nodeCode("a1")
                .nodeType(WorkflowStatuses.NODE_APPROVE)
                .nodeName("一审")
                .assigneeType("USER")
                .assigneeRef("1")
                .approveMode("SINGLE")
                .build());
        List<FlowDefNode> after = List.of(FlowDefNode.builder()
                .nodeCode("a1")
                .nodeType(WorkflowStatuses.NODE_APPROVE)
                .nodeName("一审")
                .assigneeType("USER")
                .assigneeRef("2")
                .approveMode("ALL")
                .build());
        List<FlowDefSemanticChange> changes =
                FlowDefPublishDiff.diff(prev, before, List.of(), next, after, List.of());
        assertTrue(changes.stream().anyMatch(c -> FlowDefChangeKinds.META_TITLE_CHANGED.equals(c.kind())));
        assertTrue(changes.stream().anyMatch(c -> FlowDefChangeKinds.NODE_ASSIGNEE_CHANGED.equals(c.kind())));
        assertTrue(changes.stream().anyMatch(c -> FlowDefChangeKinds.NODE_APPROVE_MODE_CHANGED.equals(c.kind())));
    }
}
