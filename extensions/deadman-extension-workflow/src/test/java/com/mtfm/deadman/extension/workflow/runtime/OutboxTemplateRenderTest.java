package com.mtfm.deadman.extension.workflow.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import com.mtfm.deadman.extension.workflow.config.WorkflowPluginProperties;

import io.micrometer.core.instrument.MeterRegistry;
import tools.jackson.databind.json.JsonMapper;

/**
 * 出站模板占位符类型保留。
 */
class OutboxTemplateRenderTest {

    @Test
    @SuppressWarnings("unchecked")
    void wholePlaceholderKeepsNumericType() throws Exception {
        ObjectProvider<MeterRegistry> meters = mock(ObjectProvider.class);
        when(meters.getIfAvailable()).thenReturn(null);
        WorkflowPluginProperties properties = new WorkflowPluginProperties();
        WorkflowOutboxService service = new WorkflowOutboxService(
                null,
                null,
                new ServiceNodeConfigParser(
                        JsonMapper.builder().build(), properties, new ServiceUrlGuard(properties)),
                JsonMapper.builder().build(),
                properties,
                null,
                new WorkflowOutboxMetrics(meters),
                null);
        Method render = WorkflowOutboxService.class.getDeclaredMethod(
                "renderTemplate", Object.class, Map.class, java.util.List.class, boolean.class);
        render.setAccessible(true);
        Map<String, Object> namespaced = Map.of(
                "form", Map.of(),
                "vars", Map.of("amount", 5000),
                "nodes", Map.of());
        java.util.List<String> share = java.util.List.of("amount");
        Object result = render.invoke(service, "${amount}", namespaced, share, true);
        assertInstanceOf(Integer.class, result);
        assertEquals(5000, result);
        Object mixed = render.invoke(service, "amt=${amount}", namespaced, share, true);
        assertEquals("amt=5000", mixed);
    }
}
