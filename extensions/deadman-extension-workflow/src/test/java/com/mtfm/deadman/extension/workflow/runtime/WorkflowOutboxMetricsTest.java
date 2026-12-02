package com.mtfm.deadman.extension.workflow.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

/**
 * 出站 FAILED 指标单测。
 */
@ExtendWith(MockitoExtension.class)
class WorkflowOutboxMetricsTest {

    @Mock
    private ObjectProvider<io.micrometer.core.instrument.MeterRegistry> meterRegistry;

    @Test
    void incrementFailedWhenRegistryPresent() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        when(meterRegistry.getIfAvailable()).thenReturn(registry);

        new WorkflowOutboxMetrics(meterRegistry).incrementFailed();

        assertEquals(1.0, registry.counter("flow_outbox", "status", "FAILED").count());
    }

    @Test
    void incrementFailedIsNoopWithoutRegistry() {
        when(meterRegistry.getIfAvailable()).thenReturn(null);
        new WorkflowOutboxMetrics(meterRegistry).incrementFailed();
    }
}
