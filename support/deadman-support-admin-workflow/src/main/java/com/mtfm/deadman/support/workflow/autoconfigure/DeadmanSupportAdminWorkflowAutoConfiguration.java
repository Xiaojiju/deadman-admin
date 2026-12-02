package com.mtfm.deadman.support.workflow.autoconfigure;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.ComponentScan;

import com.mtfm.deadman.extension.workflow.spi.AssigneeResolver;
import com.mtfm.deadman.support.workflow.config.AdminWorkflowSupportProperties;

/**
 * 管理端 workflow 桥接自动配置。
 */
@AutoConfiguration
@ConditionalOnClass(AssigneeResolver.class)
@ConditionalOnProperty(prefix = "deadman.support.admin-workflow", name = "enabled", havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(AdminWorkflowSupportProperties.class)
@ComponentScan(basePackages = "com.mtfm.deadman.support.workflow")
public class DeadmanSupportAdminWorkflowAutoConfiguration {
}
