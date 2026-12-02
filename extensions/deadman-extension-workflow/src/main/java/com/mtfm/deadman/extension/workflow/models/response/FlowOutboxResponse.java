package com.mtfm.deadman.extension.workflow.models.response;

import java.time.LocalDateTime;

/**
 * 出站记录视图。
 *
 * @param id           主键
 * @param instanceId   实例 ID
 * @param nodeCode     节点编码
 * @param url          回调 URL
 * @param method       HTTP 方法
 * @param status       状态
 * @param attemptCount 尝试次数
 * @param nextRetryAt  下次重试时间
 * @param lastError    最近错误/跳过审计
 * @param responseBody 响应体
 * @param timeoutMs    超时毫秒
 * @param createTime   创建时间
 * @param updateTime   更新时间
 */
public record FlowOutboxResponse(
        Long id,
        Long instanceId,
        String nodeCode,
        String url,
        String method,
        String status,
        Integer attemptCount,
        LocalDateTime nextRetryAt,
        String lastError,
        String responseBody,
        Integer timeoutMs,
        LocalDateTime createTime,
        LocalDateTime updateTime) {
}
