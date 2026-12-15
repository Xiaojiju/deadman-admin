package com.mtfm.deadman.notification.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.common.page.PageResponse;
import com.mtfm.deadman.common.result.ResultCode;
import com.mtfm.deadman.common.spi.UserDisplayBridge;
import com.mtfm.deadman.common.spi.UserDisplaySummary;
import com.mtfm.deadman.notification.models.params.NotificationInboxPageQuery;
import com.mtfm.deadman.notification.entity.SysNotificationRecipient;
import com.mtfm.deadman.notification.enums.NotificationReadStatus;
import com.mtfm.deadman.notification.mapper.SysNotificationRecipientMapper;
import com.mtfm.deadman.notification.models.response.NotificationInboxRow;
import com.mtfm.deadman.notification.models.response.NotificationInboxResponse;
import com.mtfm.deadman.notification.models.response.NotificationInboxStatsResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 用户收件箱查询与已读标记。
 */
@Service
@RequiredArgsConstructor
public class NotificationInboxService {

    private final SysNotificationRecipientService recipientService;
    private final SysNotificationRecipientMapper recipientMapper;
    private final UserDisplayBridge userDisplayBridge;

    /**
     * 分页查询本人收件箱；通知域分页后批量经 SPI 补全发件人摘要。
     *
     * @param userId 当前用户
     * @param query  查询条件
     * @return 分页列表
     */
    public PageResponse<NotificationInboxResponse> pageInbox(Long userId, NotificationInboxPageQuery query) {
        String category = null;
        if (StringUtils.hasText(query.getCategory())) {
            category = query.getCategory().trim();
            if (!"notice".equals(category) && !"todo".equals(category)) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "消息类别须为 notice 或 todo");
            }
        }
        String keyword = StringUtils.hasText(query.getKeyword()) ? query.getKeyword().trim() : null;
        Page<NotificationInboxRow> page = new Page<>(query.resolvedCurrent(), query.resolvedSize());
        IPage<NotificationInboxRow> result = recipientMapper.selectInboxPage(
                page, userId, query.getReadStatus(), category, keyword);
        List<NotificationInboxResponse> records = assembleWithSenders(result.getRecords());
        return PageResponse.of(records, result.getTotal(), query);
    }

    /**
     * 未读数量。
     *
     * @param userId 当前用户
     * @return 未读条数
     */
    public long countUnread(Long userId) {
        return recipientService.count(new LambdaQueryWrapper<SysNotificationRecipient>()
                .eq(SysNotificationRecipient::getUserId, userId)
                .eq(SysNotificationRecipient::getReadStatus, NotificationReadStatus.UNREAD.getValue()));
    }

    /**
     * 收件箱分类数量统计（角标 / Tab，不拉列表）。
     *
     * @param userId 当前用户
     * @return 统计
     */
    public NotificationInboxStatsResponse stats(Long userId) {
        long total = recipientService.count(new LambdaQueryWrapper<SysNotificationRecipient>()
                .eq(SysNotificationRecipient::getUserId, userId));
        long unread = countUnread(userId);
        long notice = countByCategory(userId, "notice", null);
        long todo = countByCategory(userId, "todo", null);
        long unreadNotice = countByCategory(userId, "notice", NotificationReadStatus.UNREAD.getValue());
        long unreadTodo = countByCategory(userId, "todo", NotificationReadStatus.UNREAD.getValue());
        return new NotificationInboxStatsResponse(total, unread, notice, todo, unreadNotice, unreadTodo);
    }

    /**
     * 按类别（及可选阅读状态）统计收件条数。
     *
     * @param userId     收件人
     * @param category   消息类别
     * @param readStatus 阅读状态，可空表示全部
     * @return 条数
     */
    private long countByCategory(Long userId, String category, Integer readStatus) {
        LambdaQueryWrapper<SysNotificationRecipient> wrapper = new LambdaQueryWrapper<SysNotificationRecipient>()
                .eq(SysNotificationRecipient::getUserId, userId)
                .apply(
                        "EXISTS (SELECT 1 FROM sys_notification n WHERE n.id = notification_id AND n.category = {0})",
                        category);
        if (readStatus != null) {
            wrapper.eq(SysNotificationRecipient::getReadStatus, readStatus);
        }
        return recipientMapper.selectCount(wrapper);
    }

    /**
     * 标记单条已读。
     *
     * @param userId      当前用户
     * @param recipientId 收件记录主键
     */
    @Transactional(rollbackFor = Exception.class)
    public void markRead(Long userId, Long recipientId) {
        SysNotificationRecipient recipient = requireOwnedRecipient(userId, recipientId);
        if (recipient.getReadStatus() == NotificationReadStatus.READ.getValue()) {
            return;
        }
        recipient.setReadStatus(NotificationReadStatus.READ.getValue());
        recipient.setReadTime(LocalDateTime.now());
        recipientService.updateById(recipient);
    }

    /**
     * 全部标记已读。
     *
     * @param userId 当前用户
     */
    @Transactional(rollbackFor = Exception.class)
    public void markAllRead(Long userId) {
        List<SysNotificationRecipient> unread = recipientService.list(new LambdaQueryWrapper<SysNotificationRecipient>()
                .eq(SysNotificationRecipient::getUserId, userId)
                .eq(SysNotificationRecipient::getReadStatus, NotificationReadStatus.UNREAD.getValue()));
        if (unread.isEmpty()) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        for (SysNotificationRecipient recipient : unread) {
            recipient.setReadStatus(NotificationReadStatus.READ.getValue());
            recipient.setReadTime(now);
        }
        recipientService.updateBatchById(unread);
    }

    /**
     * 标记单条未读。
     *
     * @param userId      当前用户
     * @param recipientId 收件记录主键
     */
    @Transactional(rollbackFor = Exception.class)
    public void markUnread(Long userId, Long recipientId) {
        requireOwnedRecipient(userId, recipientId);
        recipientService.update(new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<SysNotificationRecipient>()
                .eq(SysNotificationRecipient::getId, recipientId)
                .eq(SysNotificationRecipient::getUserId, userId)
                .set(SysNotificationRecipient::getReadStatus, NotificationReadStatus.UNREAD.getValue())
                .set(SysNotificationRecipient::getReadTime, null));
    }

    /**
     * 删除本人收件记录。
     *
     * @param userId       当前用户
     * @param recipientIds 收件记录主键列表
     */
    @Transactional(rollbackFor = Exception.class)
    public void removeRecipients(Long userId, List<Long> recipientIds) {
        recipientService.remove(new LambdaQueryWrapper<SysNotificationRecipient>()
                .eq(SysNotificationRecipient::getUserId, userId)
                .in(SysNotificationRecipient::getId, recipientIds));
    }

    /**
     * 将通知域行与发件人摘要合并为对外 VO。
     *
     * @param rows 通知域分页行
     * @return 含发件人摘要的列表项
     */
    private List<NotificationInboxResponse> assembleWithSenders(List<NotificationInboxRow> rows) {
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        List<Long> senderIds = rows.stream()
                .map(NotificationInboxRow::senderUserId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, UserDisplaySummary> senders = userDisplayBridge.findSummariesByIds(senderIds);
        return rows.stream().map(row -> toVo(row, senders.get(row.senderUserId()))).toList();
    }

    private NotificationInboxResponse toVo(NotificationInboxRow row, UserDisplaySummary sender) {
        return new NotificationInboxResponse(
                row.recipientId(),
                row.notificationId(),
                row.title(),
                row.content(),
                row.readStatus(),
                row.readTime(),
                row.createTime(),
                row.structuredContent(),
                row.senderUserId(),
                sender == null ? null : sender.userCode(),
                sender == null ? null : sender.nickname(),
                sender == null ? null : sender.username(),
                sender == null ? null : sender.avatarFileId(),
                sender == null ? null : sender.primaryDepartmentName(),
                sender == null ? null : sender.primaryPositionName(),
                row.category(),
                row.priority(),
                row.targetType());
    }

    private SysNotificationRecipient requireOwnedRecipient(Long userId, Long recipientId) {
        SysNotificationRecipient recipient = recipientService.getById(recipientId);
        if (recipient == null || !userId.equals(recipient.getUserId())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "站内信不存在");
        }
        return recipient;
    }
}
