package com.mtfm.deadman.extension.workflow.runtime;

import java.util.Collections;
import java.util.Map;

import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.SimpleEvaluationContext;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;

/**
 * 网关条件求值：受限 SpEL，命名空间 {@code #form} / {@code #vars} / {@code #nodes}。
 * <p>使用 {@link SimpleEvaluationContext}，禁止 {@code T()} / 构造器等类型引用，避免流程配置 RCE。
 */
@Component
public class GatewayConditionEvaluator {

    private final ExpressionParser parser = new SpelExpressionParser();

    /**
     * 对条件表达式求布尔值。
     *
     * @param expression SpEL，例如 {@code #form['amount'] > 1000}、{@code #vars['quota']['amount'] > 1000}
     * @param vars       {@link FlowVarService#conditionVars} 根 Map
     * @return 是否命中
     */
    public boolean matches(String expression, Map<String, Object> vars) {
        if (!StringUtils.hasText(expression)) {
            return false;
        }
        Map<String, Object> root = vars == null ? Collections.emptyMap() : vars;
        Map<String, Object> form = asMap(root.get("form"));
        Map<String, Object> varsNs = asMap(root.get("vars"));
        Map<String, Object> nodes = asMap(root.get("nodes"));
        try {
            SimpleEvaluationContext context = SimpleEvaluationContext.forReadOnlyDataBinding()
                    .withInstanceMethods()
                    .build();
            context.setVariable("form", form);
            context.setVariable("vars", varsNs);
            context.setVariable("nodes", nodes);
            Boolean value = parser.parseExpression(expression.trim()).getValue(context, Boolean.class);
            return Boolean.TRUE.equals(value);
        } catch (RuntimeException ex) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_GATEWAY_CONDITION_INVALID,
                    "result.WORKFLOW_GATEWAY_CONDITION_INVALID",
                    "网关条件求值失败：" + ex.getMessage(),
                    ex.getMessage());
        }
    }

    private static Map<String, Object> asMap(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> out = new java.util.LinkedHashMap<>();
            for (Map.Entry<?, ?> e : map.entrySet()) {
                if (e.getKey() instanceof String key) {
                    out.put(key, e.getValue());
                }
            }
            return out;
        }
        return Collections.emptyMap();
    }
}
