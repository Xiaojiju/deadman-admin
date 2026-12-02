package com.mtfm.deadman.extension.workflow.runtime;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import io.micrometer.core.instrument.MeterRegistry;

import lombok.RequiredArgsConstructor;

/**
 * 出站队列监控指标（无 MeterRegistry 时静默跳过）。
 */
@Component
@RequiredArgsConstructor
public class WorkflowOutboxMetrics {

    private static final String METRIC_NAME = "flow_outbox";
    private static final String TAG_STATUS = "status";

    private final ObjectProvider<MeterRegistry> meterRegistry;

    /**
     * 永久失败（FAILED）计数 +1。
     */
    public void incrementFailed() {
        MeterRegistry registry = meterRegistry.getIfAvailable();
        if (registry == null) {
            return;
        }
        registry.counter(METRIC_NAME, TAG_STATUS, "FAILED").increment();
    }
}
