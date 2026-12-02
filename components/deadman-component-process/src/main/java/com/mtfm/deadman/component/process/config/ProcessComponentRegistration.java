package com.mtfm.deadman.component.process.config;

import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.mtfm.deadman.core.component.DeadmanComponentDescriptor;
import com.mtfm.deadman.core.component.models.response.DeadmanComponentUiHints;

/**
 * 流程中心组件向核心注册表贡献描述信息。
 */
@Configuration
@ConditionalOnProperty(prefix = "deadman.component.process", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ProcessComponentRegistration {

    /**
     * 注册流程中心组件描述符。
     *
     * @return 组件描述符
     */
    @Bean
    DeadmanComponentDescriptor processDeadmanComponentDescriptor() {
        return new DeadmanComponentDescriptor(
                "process",
                "流程中心",
                "管理端流程定义、发起与待办办理（覆盖 workflow 引擎）",
                "/api/process",
                80,
                new DeadmanComponentUiHints("/api/process", List.of("definition", "instance", "task")));
    }
}
