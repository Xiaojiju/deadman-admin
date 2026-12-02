package com.mtfm.deadman.extension.workflow.runtime;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * SERVICE 出站定时轮询。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "deadman.plugin.workflow", name = "enabled", havingValue = "true", matchIfMissing = true)
public class WorkflowOutboxScheduler {

    private final WorkflowOutboxDispatcher workflowOutboxDispatcher;

    /**
     * 按配置 cron 拉取并处理到期出站。
     */
    @Scheduled(cron = "${deadman.plugin.workflow.service.outbox-cron:0/5 * * * * ?}")
    public void tick() {
        int n = workflowOutboxDispatcher.dispatchDue();
        if (n > 0) {
            log.debug("SERVICE 出站本轮处理 {} 条", n);
        }
    }
}
