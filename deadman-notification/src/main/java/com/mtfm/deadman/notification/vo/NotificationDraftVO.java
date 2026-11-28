package com.mtfm.deadman.notification.vo;

import java.time.LocalDateTime;

/**
 * 站内信草稿详情。
 *
 * @param id                  草稿主键
 * @param title               标题
 * @param content             Markdown 正文
 * @param targetType          目标类型
 * @param targetPayloadJson   目标参数 JSON
 * @param senderUserId        作者
 * @param structuredContent   编排画布 JSON
 * @param category            消息类别
 * @param priority            紧急程度
 * @param status              状态（draft）
 * @param createTime          创建时间
 * @param updateTime          更新时间
 */
public record NotificationDraftVO(
        Long id,
        String title,
        String content,
        Integer targetType,
        String targetPayloadJson,
        Long senderUserId,
        String structuredContent,
        String category,
        String priority,
        String status,
        LocalDateTime createTime,
        LocalDateTime updateTime) {
}
