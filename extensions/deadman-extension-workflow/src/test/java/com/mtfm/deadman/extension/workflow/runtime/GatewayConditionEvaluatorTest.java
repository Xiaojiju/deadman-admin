package com.mtfm.deadman.extension.workflow.runtime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;

/**
 * 网关条件求值：正常命中与 SpEL 类型引用拒绝。
 */
class GatewayConditionEvaluatorTest {

    private final GatewayConditionEvaluator evaluator = new GatewayConditionEvaluator();

    @Test
    void matchesFormFieldComparison() {
        Map<String, Object> vars = Map.of(
                "form", Map.of("amount", 5000),
                "vars", Map.of("quota", Map.of("amount", 5000)),
                "nodes", Map.of());
        assertTrue(evaluator.matches("#form['amount'] > 1000", vars));
        assertFalse(evaluator.matches("#form['amount'] > 9000", vars));
        assertTrue(evaluator.matches("#vars['quota']['amount'] > 1000", vars));
    }

    @Test
    void rejectsTypeReferenceAsRceSurface() {
        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> evaluator.matches(
                        "T(java.lang.Runtime).getRuntime().exec('true') == null", Map.of()));
        assertTrue(ex.getCode() == WorkflowErrorCodes.WORKFLOW_GATEWAY_CONDITION_INVALID
                || ex.getMessage() != null);
    }
}
