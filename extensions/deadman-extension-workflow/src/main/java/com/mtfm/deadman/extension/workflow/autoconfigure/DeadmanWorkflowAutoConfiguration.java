package com.mtfm.deadman.extension.workflow.autoconfigure;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.scheduling.annotation.EnableScheduling;

import com.mtfm.deadman.extension.workflow.config.WorkflowPluginProperties;
import com.mtfm.deadman.extension.workflow.runtime.HttpWorkflowServiceInvoker;
import com.mtfm.deadman.extension.workflow.runtime.ServiceUrlGuard;
import com.mtfm.deadman.extension.workflow.spi.WorkflowServiceInvoker;

/**
 * 持久化流程引擎扩展自动配置。
 */
@AutoConfiguration
@EnableScheduling
@EnableConfigurationProperties(WorkflowPluginProperties.class)
@ConditionalOnProperty(prefix = "deadman.plugin.workflow", name = "enabled", havingValue = "true", matchIfMissing = true)
@MapperScan("com.mtfm.deadman.extension.workflow.mapper")
@ComponentScan(basePackages = "com.mtfm.deadman.extension.workflow")
public class DeadmanWorkflowAutoConfiguration {

    /**
     * 默认 HTTP Webhook 调用器（出站调度使用）；业务方可提供 {@link WorkflowServiceInvoker} 覆盖。
     *
     * @param serviceUrlGuard URL 防 SSRF
     * @return 调用器
     */
    @Bean
    @ConditionalOnMissingBean(WorkflowServiceInvoker.class)
    public WorkflowServiceInvoker workflowServiceInvoker(ServiceUrlGuard serviceUrlGuard) {
        return new HttpWorkflowServiceInvoker(serviceUrlGuard);
    }
}
