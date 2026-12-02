package com.mtfm.deadman.app.workflow;

import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import com.mtfm.deadman.extension.workflow.entity.FlowDefNode;
import com.mtfm.deadman.extension.workflow.entity.FlowInstance;
import com.mtfm.deadman.extension.workflow.spi.WorkflowEventListener;

/**
 * 集成测试用事件计数器。
 */
@TestConfiguration
public class WorkflowTestEventListeners {

    /** 服务永久失败次数 */
    public static final AtomicInteger SERVICE_FAILS = new AtomicInteger();

    /**
     * 统计 onServiceFailed。
     *
     * @return 监听器
     */
    @Bean
    WorkflowEventListener countingServiceFailedListener() {
        return new WorkflowEventListener() {
            @Override
            public void onServiceFailed(FlowInstance instance, FlowDefNode node, String error) {
                SERVICE_FAILS.incrementAndGet();
            }
        };
    }
}
