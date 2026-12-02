package com.mtfm.deadman.component.process.autoconfigure;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.ComponentScan;

import com.mtfm.deadman.component.process.config.ProcessComponentProperties;
import com.mtfm.deadman.extension.workflow.service.WorkflowRuntimeService;

/**
 * 管理端流程中心组件自动配置（覆盖 workflow 引擎；含归档等高级能力）。
 */
@AutoConfiguration
@ConditionalOnClass(WorkflowRuntimeService.class)
@EnableConfigurationProperties(ProcessComponentProperties.class)
@ConditionalOnProperty(prefix = "deadman.component.process", name = "enabled", havingValue = "true", matchIfMissing = true)
@MapperScan("com.mtfm.deadman.component.process.mapper")
@ComponentScan(basePackages = "com.mtfm.deadman.component.process")
public class DeadmanProcessComponentAutoConfiguration {
}
