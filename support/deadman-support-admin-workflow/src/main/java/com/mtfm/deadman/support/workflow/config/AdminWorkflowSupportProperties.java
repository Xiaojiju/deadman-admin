package com.mtfm.deadman.support.workflow.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import lombok.Data;

/**
 * 管理端 workflow 桥接配置。
 */
@Data
@ConfigurationProperties(prefix = "deadman.support.admin-workflow")
public class AdminWorkflowSupportProperties {

    /** 是否启用管理端 workflow 桥接 */
    private boolean enabled = true;
}
