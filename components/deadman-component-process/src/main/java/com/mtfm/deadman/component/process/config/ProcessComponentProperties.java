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

    /**
     * 启动时是否写入演示流程定义与实例（幂等：已存在种子定义键则跳过）。
     * <p>默认关闭，避免污染真实编排数据；联调可显式开启。
     */
    private boolean seedDemoData = false;
}
