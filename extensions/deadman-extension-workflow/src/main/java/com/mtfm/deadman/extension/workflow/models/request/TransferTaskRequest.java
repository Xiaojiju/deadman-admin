package com.mtfm.deadman.extension.workflow.models.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 转办任务请求。
 *
 * @param targetUserId 目标办理人用户 ID（字符串雪花，避免前端精度丢失）
 * @param comment      转办说明
 */
public record TransferTaskRequest(
        @NotBlank @Size(max = 64) String targetUserId, @Size(max = 2000) String comment) {
}
