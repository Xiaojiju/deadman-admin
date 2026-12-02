package com.mtfm.deadman.extension.workflow.config;

import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

import lombok.Data;

/**
 * 持久化流程引擎扩展配置。
 */
@Data
@ConfigurationProperties(prefix = "deadman.plugin.workflow")
public class WorkflowPluginProperties {

    /** 是否启用流程引擎扩展 */
    private boolean enabled = true;

    /** 服务节点 Webhook 相关 */
    private Service service = new Service();

    /**
     * SERVICE 节点默认与上限超时、出站调度。
     */
    @Data
    public static class Service {

        /** 缺省超时毫秒 */
        private int defaultTimeoutMs = 5000;

        /** 允许的最大超时毫秒 */
        private int maxTimeoutMs = 30000;

        /** 出站轮询 cron */
        private String outboxCron = "0/5 * * * * ?";

        /** 每轮最多处理条数 */
        private int outboxBatchSize = 20;

        /** 失败最大重试次数 */
        private int outboxMaxAttempts = 5;

        /** 重试间隔秒 */
        private int outboxRetrySeconds = 30;

        /** RUNNING 超时回收秒（覆盖发送中进程崩溃） */
        private int outboxRunningTimeoutSeconds = 300;

        /**
         * 出站 host 白名单（小写比较）。为空时拒绝内网/回环；非空时仅允许名单内 host。
         */
        private List<String> allowedHosts = new ArrayList<>();

        /**
         * 是否允许解析到内网/回环地址。白名单命中后仍会 DNS 解析；默认 false 防 DNS 重绑定。
         */
        private boolean allowPrivateHosts = false;
    }
}
