package com.mtfm.deadman.notification.models.response;

/**
 * 收件箱数量统计（供角标与筛选 Tab，避免拉全量列表）。
 *
 * @param total         全部条数
 * @param unread        未读条数
 * @param notice        公告类条数
 * @param todo          待办类条数
 * @param unreadNotice  公告类未读条数
 * @param unreadTodo    待办类未读条数
 */
public record NotificationInboxStatsResponse(
        long total,
        long unread,
        long notice,
        long todo,
        long unreadNotice,
        long unreadTodo) {
}
