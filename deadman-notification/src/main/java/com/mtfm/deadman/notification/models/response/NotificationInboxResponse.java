package com.mtfm.deadman.notification.models.response;

import java.time.LocalDateTime;

/**
 * 收件箱列表项（通知域字段 + SPI 补全的发件人摘要）。
 *
 * @param recipientId          收件记录主键
 * @param notificationId       通知主键
 * @param title                标题
 * @param content              正文摘要（列表可截断展示）
 * @param readStatus           阅读状态
 * @param readTime             阅读时间
 * @param createTime           接收时间
 * @param structuredContent    结构化正文
 * @param senderUserId         发送人用户 ID
 * @param senderUserCode       发送人对外编码
 * @param senderNickname       发送人昵称
 * @param senderUsername       发送人登录名
 * @param senderAvatarFileId   发送人头像文件 ID
 * @param senderDepartment     发送人主部门名称
 * @param senderPosition       发送人主职位名称
 * @param category             消息类别：notice-公告，todo-待办
 * @param priority             紧急程度：normal-普通，urgent-紧急
 * @param targetType           目标类型
 */
public record NotificationInboxResponse(
        Long recipientId,
        Long notificationId,
        String title,
        String content,
        Integer readStatus,
        LocalDateTime readTime,
        LocalDateTime createTime,
        String structuredContent,
        Long senderUserId,
        String senderUserCode,
        String senderNickname,
        String senderUsername,
        Long senderAvatarFileId,
        String senderDepartment,
        String senderPosition,
        String category,
        String priority,
        Integer targetType) {
}
