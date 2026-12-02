package com.mtfm.deadman.notification.models.response;

/**
 * 已发送汇总指标，全部来自真实发送与阅读记录。
 *
 * @param sentCount            累计发送条数
 * @param coverageCount        覆盖用户人次（各条投递人数之和）
 * @param averageDeliveryRate  平均到达率，0–1；尚无投递时为 null
 * @param readRate24h          24 小时已读率，0–1；尚无投递时为 null
 */
public record NotificationSentStatsResponse(
    long sentCount, long coverageCount, Double averageDeliveryRate, Double readRate24h) {
}
