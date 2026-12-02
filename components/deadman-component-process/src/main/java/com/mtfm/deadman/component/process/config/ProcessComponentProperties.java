package com.mtfm.deadman.component.process.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import lombok.Data;

/**
 * 管理端流程中心组件配置。
 */
@Data
@ConfigurationProperties(prefix = "deadman.component.process")
public class ProcessComponentProperties {

    /** 是否启用流程中心组件 */
    private boolean enabled = true;
}
