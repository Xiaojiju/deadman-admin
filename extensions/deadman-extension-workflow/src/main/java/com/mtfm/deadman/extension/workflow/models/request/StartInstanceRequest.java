package com.mtfm.deadman.extension.workflow.models.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 发起流程实例请求。
 *
 * @param defKey   流程定义键
 * @param formJson 业务表单 JSON（可空）
 */
public record StartInstanceRequest(
        @NotBlank @Size(max = 64) String defKey, @Size(max = 1_000_000) String formJson) {
}
