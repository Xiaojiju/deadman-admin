package com.mtfm.deadman.extension.workflow.models.request;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

/**
 * 后加签请求：同节点插入审批待办，当前办理人保持 PENDING。
 *
 * @param userIds 加签人用户 ID 列表（字符串雪花）
 * @param comment 加签说明
 */
public record AddSignTaskRequest(
        @NotEmpty List<@Size(max = 64) String> userIds, @Size(max = 2000) String comment) {
}
