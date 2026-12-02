package com.mtfm.deadman.notification.models.response;

import java.time.LocalDateTime;

/**
 * 收件箱分页查询行（仅通知域字段，发件人展示在 Service 层补全）。
 *
 * @param recipientId       收件记录主键
 * @param notificationId    通知主键
 * @param title             标题
 * @param content           正文
 * @param readStatus        阅读状态
 * @param readTime          阅读时间
 * @param createTime        接收时间
 * @param structuredContent 结构化正文
 * @param senderUserId      发送人用户 ID
 * @param category          消息类别
 * @param priority          紧急程度
 * @param targetType        目标类型
 */
public record NotificationInboxRow(
        Long recipientId,
        Long notificationId,
        String title,
        String content,
        Integer readStatus,
        LocalDateTime readTime,
        LocalDateTime createTime,
        String structuredContent,
        Long senderUserId,
        String category,
        String priority,
        Integer targetType) {
}
