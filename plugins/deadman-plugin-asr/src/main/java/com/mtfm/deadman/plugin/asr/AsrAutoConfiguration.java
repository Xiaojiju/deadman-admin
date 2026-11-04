package com.mtfm.deadman.plugin.asr;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/** 独立语音识别插件自动装配。 */
@AutoConfiguration
@EnableConfigurationProperties(AsrProperties.class)
@ConditionalOnProperty(prefix = "deadman.plugin.asr", name = "enabled", havingValue = "true")
public class AsrAutoConfiguration {
    /** @param properties 插件配置 @return 可替换的语音识别服务 */
    @Bean
    @ConditionalOnMissingBean
    AsrService asrService(AsrProperties properties) {
        return new AsrService(properties);
    }
}
