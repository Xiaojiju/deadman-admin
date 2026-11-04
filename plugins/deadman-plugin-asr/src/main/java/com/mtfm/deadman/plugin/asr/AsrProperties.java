package com.mtfm.deadman.plugin.asr;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** 腾讯语音识别服务端配置。 */
@Data
@ConfigurationProperties("deadman.plugin.asr")
public class AsrProperties {
    /** 腾讯云 SecretId */
    private String secretId;
    /** 腾讯云 SecretKey */
    private String secretKey;
    /** 中文通用识别模型，可切换为已开通的方言模型 */
    private String engine = "16k_zh";
}
