package com.mtfm.deadman.extension.workflow.models.request;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

/**
 * 抄送任务请求。
 *
 * @param userIds 被抄送用户 ID 列表（字符串雪花）
 * @param comment 抄送说明
 */
public record CcTaskRequest(
        @NotEmpty List<@Size(max = 64) String> userIds, @Size(max = 2000) String comment) {
}
