package com.mtfm.deadman.notification.vo;

import java.time.LocalDateTime;

/**
 * 已发送通知摘要。到达率与已读率均按真实收件记录计算，不会写死示例百分比。
 *
 * @param id                  通知主键
 * @param title               标题
 * @param content             正文
 * @param targetType          目标类型
 * @param recipientCount      投递人数（成功写入收件记录的人数）
 * @param senderUserId        发送人
 * @param createTime          发送时间
 * @param structuredContent   结构化正文
 * @param category            消息类别：notice-公告，todo-待办
 * @param priority            紧急程度
 * @param readCount           已读人数
 * @param readWithin24hCount  发送后 24 小时内已读人数
 * @param deliveryRate        到达率，0–1；当前实现只为解析成功的用户写收件记录，有收件人时为 1
 * @param readRate            已读率，0–1；无收件人时为 null
 * @param readRate24h         24 小时已读率，0–1；无收件人时为 null
 */
public record NotificationSentVO(
        Long id,
        String title,
        String content,
        Integer targetType,
        Integer recipientCount,
        Long senderUserId,
        LocalDateTime createTime,
        String structuredContent,
        String category,
        String priority,
        int readCount,
        int readWithin24hCount,
        Double deliveryRate,
        Double readRate,
        Double readRate24h) {
}
