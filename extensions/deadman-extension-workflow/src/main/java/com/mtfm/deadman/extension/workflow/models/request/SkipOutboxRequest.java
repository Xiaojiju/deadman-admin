package com.mtfm.deadman.extension.workflow.models.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 跳过失败出站请求。
 *
 * @param reason 跳过原因（必填，写入审计）
 */
public record SkipOutboxRequest(
        @NotBlank @Size(max = 500) String reason) {
}
