package com.mtfm.deadman.notification.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.common.page.PageResponse;
import com.mtfm.deadman.common.result.ResultCode;
import com.mtfm.deadman.notification.models.params.NotificationDraftPageQuery;
import com.mtfm.deadman.notification.models.params.NotificationSentPageQuery;
import com.mtfm.deadman.notification.models.request.SaveNotificationDraftRequest;
import com.mtfm.deadman.notification.models.request.SendNotificationRequest;
import com.mtfm.deadman.notification.entity.SysNotification;
import com.mtfm.deadman.notification.entity.SysNotificationRecipient;
import com.mtfm.deadman.notification.enums.NotificationReadStatus;
import com.mtfm.deadman.notification.enums.NotificationStatus;
import com.mtfm.deadman.notification.mapper.SysNotificationMapper;
import com.mtfm.deadman.notification.models.response.NotificationDraftResponse;
import com.mtfm.deadman.notification.models.response.NotificationSendResultResponse;
import com.mtfm.deadman.notification.models.response.NotificationSentStatsResponse;
import com.mtfm.deadman.notification.models.response.NotificationSentResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 站内信发送、草稿与管理端查询。
 */
@Service
@RequiredArgsConstructor
public class NotificationSendService {

    private static final int RECIPIENT_BATCH_SIZE = 500;
    private static final String UNNAMED_DRAFT_TITLE = "未命名草稿";

    private final SysNotificationMapper sysNotificationMapper;
    private final SysNotificationRecipientService recipientService;
    private final NotificationTargetResolver targetResolver;
    private final NotificationPushService pushService;
    private final JsonMapper jsonMapper;

    /**
     * 发送站内信：持久化后推送 WebSocket。
     */
    @Transactional(rollbackFor = Exception.class)
    public NotificationSendResultResponse send(Long senderUserId, SendNotificationRequest request) {
        return deliver(senderUserId, null, request);
    }

    /**
     * 将草稿转为正式发送。
     */
    @Transactional(rollbackFor = Exception.class)
    public NotificationSendResultResponse sendDraft(Long senderUserId, Long draftId, SendNotificationRequest request) {
        return deliver(senderUserId, draftId, request);
    }

    /**
     * 新建草稿（不投递收件人）。
     */
    @Transactional(rollbackFor = Exception.class)
    public NotificationDraftResponse createDraft(Long senderUserId, SaveNotificationDraftRequest request) {
        SysNotification notification = buildDraftEntity(senderUserId, request);
        sysNotificationMapper.insert(notification);
        return toDraftResponse(notification);
    }

    /**
     * 更新本人草稿。
     */
    @Transactional(rollbackFor = Exception.class)
    public NotificationDraftResponse updateDraft(Long senderUserId, Long draftId, SaveNotificationDraftRequest request) {
        SysNotification notification = requireOwnDraft(senderUserId, draftId);
        applyDraftFields(notification, request);
        sysNotificationMapper.updateById(notification);
        return toDraftResponse(sysNotificationMapper.selectById(notification.getId()));
    }

    /**
     * 分页查询本人草稿。
     */
    public PageResponse<NotificationDraftResponse> pageDrafts(Long senderUserId, NotificationDraftPageQuery query) {
        LambdaQueryWrapper<SysNotification> wrapper = new LambdaQueryWrapper<SysNotification>()
                .eq(SysNotification::getSenderUserId, senderUserId)
                .eq(SysNotification::getStatus, NotificationStatus.DRAFT.getValue())
                .orderByDesc(SysNotification::getUpdateTime);
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.like(SysNotification::getTitle, query.getKeyword().trim());
        }
        Page<SysNotification> page = sysNotificationMapper.selectPage(
                new Page<>(query.resolvedCurrent(), query.resolvedSize()), wrapper);
        List<NotificationDraftResponse> records = page.getRecords().stream().map(this::toDraftResponse).toList();
        return PageResponse.of(records, page.getTotal(), query);
    }

    /**
     * 草稿详情（本人）。
     */
    public NotificationDraftResponse getDraft(Long senderUserId, Long draftId) {
        return toDraftResponse(requireOwnDraft(senderUserId, draftId));
    }

    /**
     * 删除本人草稿。
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteDraft(Long senderUserId, Long draftId) {
        SysNotification notification = requireOwnDraft(senderUserId, draftId);
        sysNotificationMapper.deleteById(notification.getId());
    }

    /**
     * 分页查询已发送通知（不含草稿）。
     */
    public PageResponse<NotificationSentResponse> pageSent(NotificationSentPageQuery query) {
        LambdaQueryWrapper<SysNotification> wrapper = new LambdaQueryWrapper<SysNotification>()
                .and(w -> w.eq(SysNotification::getStatus, NotificationStatus.SENT.getValue())
                        .or()
                        .isNull(SysNotification::getStatus))
                .orderByDesc(SysNotification::getCreateTime);
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.like(SysNotification::getTitle, query.getKeyword().trim());
        }
        if (StringUtils.hasText(query.getCategory())) {
            String category = query.getCategory().trim();
            if (!"notice".equals(category) && !"todo".equals(category)) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "消息类别须为 notice 或 todo");
            }
            wrapper.eq(SysNotification::getCategory, category);
        }
        if (query.getTargetType() != null) {
            wrapper.eq(SysNotification::getTargetType, query.getTargetType());
        }
        Page<SysNotification> page = sysNotificationMapper.selectPage(
                new Page<>(query.resolvedCurrent(), query.resolvedSize()), wrapper);
        Map<Long, ReceiptStats> receipts = loadReceiptStats(page.getRecords());
        List<NotificationSentResponse> records = page.getRecords().stream()
                .map(item -> toSentResponse(item, receipts.getOrDefault(item.getId(), ReceiptStats.EMPTY)))
                .toList();
        return PageResponse.of(records, page.getTotal(), query);
    }

    /**
     * 已发送汇总指标（不含草稿）。
     */
    public NotificationSentStatsResponse stats() {
        List<SysNotification> all = sysNotificationMapper.selectList(
                new LambdaQueryWrapper<SysNotification>()
                        .and(w -> w.eq(SysNotification::getStatus, NotificationStatus.SENT.getValue())
                                .or()
                                .isNull(SysNotification::getStatus)));
        long sentCount = all.size();
        long coverageCount = all.stream()
                .mapToLong(item -> item.getRecipientCount() == null ? 0 : item.getRecipientCount())
                .sum();
        if (coverageCount <= 0) {
            return new NotificationSentStatsResponse(sentCount, 0L, null, null);
        }
        Map<Long, ReceiptStats> receipts = loadReceiptStats(all);
        long readWithin24h = all.stream()
                .mapToLong(item -> receipts.getOrDefault(item.getId(), ReceiptStats.EMPTY).readWithin24hCount())
                .sum();
        return new NotificationSentStatsResponse(sentCount, coverageCount, 1.0d, rate(readWithin24h, coverageCount));
    }

    private NotificationSendResultResponse deliver(
            Long senderUserId, Long draftId, SendNotificationRequest request) {
        Set<Long> userIds = targetResolver.resolveUserIds(request);

        SysNotification notification;
        if (draftId != null) {
            notification = requireOwnDraft(senderUserId, draftId);
            notification.setTitle(request.title().trim());
            notification.setContent(request.content().trim());
            notification.setStructuredContent(request.structuredContent());
            notification.setTargetType(request.targetType());
            notification.setTargetPayloadJson(buildTargetPayloadJson(request));
            notification.setRecipientCount(userIds.size());
            notification.setCategory(normalizeCategory(request.category()));
            notification.setPriority(normalizePriority(request.priority()));
            notification.setStatus(NotificationStatus.SENT.getValue());
            sysNotificationMapper.updateById(notification);
        } else {
            notification = SysNotification.builder()
                    .title(request.title().trim())
                    .content(request.content().trim())
                    .structuredContent(request.structuredContent())
                    .targetType(request.targetType())
                    .targetPayloadJson(buildTargetPayloadJson(request))
                    .senderUserId(senderUserId)
                    .recipientCount(userIds.size())
                    .category(normalizeCategory(request.category()))
                    .priority(normalizePriority(request.priority()))
                    .status(NotificationStatus.SENT.getValue())
                    .build();
            sysNotificationMapper.insert(notification);
        }

        List<SysNotificationRecipient> recipients = new ArrayList<>(userIds.size());
        for (Long userId : userIds) {
            recipients.add(recipientService.buildUnread(notification.getId(), userId));
        }
        recipientService.saveBatch(recipients, RECIPIENT_BATCH_SIZE);

        pushService.push(notification, userIds);
        return new NotificationSendResultResponse(notification.getId(), userIds.size());
    }

    private SysNotification buildDraftEntity(Long senderUserId, SaveNotificationDraftRequest request) {
        SysNotification notification = SysNotification.builder()
                .senderUserId(senderUserId)
                .recipientCount(0)
                .status(NotificationStatus.DRAFT.getValue())
                .build();
        applyDraftFields(notification, request);
        return notification;
    }

    private void applyDraftFields(SysNotification notification, SaveNotificationDraftRequest request) {
        String title = StringUtils.hasText(request.title()) ? request.title().trim() : UNNAMED_DRAFT_TITLE;
        String content = request.content() == null ? "" : request.content();
        Integer targetType = request.targetType() == null ? 4 : request.targetType();
        notification.setTitle(title);
        notification.setContent(content);
        notification.setStructuredContent(request.structuredContent());
        notification.setTargetType(targetType);
        notification.setTargetPayloadJson(buildTargetPayloadJson(
                request.userIds(), request.departmentIds(), request.positionIds()));
        notification.setCategory(normalizeCategory(request.category()));
        notification.setPriority(normalizePriority(request.priority()));
        notification.setRecipientCount(0);
        notification.setStatus(NotificationStatus.DRAFT.getValue());
    }

    private SysNotification requireOwnDraft(Long senderUserId, Long draftId) {
        SysNotification notification = sysNotificationMapper.selectById(draftId);
        if (notification == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "草稿不存在");
        }
        if (!Objects.equals(notification.getSenderUserId(), senderUserId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权操作该草稿");
        }
        if (!NotificationStatus.DRAFT.getValue().equals(notification.getStatus())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "该通知不是草稿");
        }
        return notification;
    }

    private String buildTargetPayloadJson(SendNotificationRequest request) {
        return buildTargetPayloadJson(request.userIds(), request.departmentIds(), request.positionIds());
    }

    private String buildTargetPayloadJson(
            List<Long> userIds, List<Long> departmentIds, List<Long> positionIds) {
        Map<String, Object> payload = Map.of(
                "userIds", userIds == null ? List.of() : userIds,
                "departmentIds", departmentIds == null ? List.of() : departmentIds,
                "positionIds", positionIds == null ? List.of() : positionIds);
        try {
            return jsonMapper.writeValueAsString(payload);
        } catch (Exception ex) {
            throw new IllegalStateException("目标参数序列化失败", ex);
        }
    }

    private NotificationDraftResponse toDraftResponse(SysNotification item) {
        return new NotificationDraftResponse(
                item.getId(),
                item.getTitle(),
                item.getContent(),
                item.getTargetType(),
                item.getTargetPayloadJson(),
                item.getSenderUserId(),
                item.getStructuredContent(),
                item.getCategory(),
                item.getPriority(),
                item.getStatus(),
                item.getCreateTime(),
                item.getUpdateTime());
    }

    private NotificationSentResponse toSentResponse(SysNotification item, ReceiptStats stats) {
        int delivered = item.getRecipientCount() == null ? 0 : item.getRecipientCount();
        return new NotificationSentResponse(
                item.getId(),
                item.getTitle(),
                item.getContent(),
                item.getTargetType(),
                item.getRecipientCount(),
                item.getSenderUserId(),
                item.getCreateTime(),
                item.getStructuredContent(),
                item.getCategory(),
                item.getPriority(),
                stats.readCount(),
                stats.readWithin24hCount(),
                delivered > 0 ? 1.0d : null,
                rate(stats.readCount(), delivered),
                rate(stats.readWithin24hCount(), delivered));
    }

    private Map<Long, ReceiptStats> loadReceiptStats(List<SysNotification> notifications) {
        if (notifications == null || notifications.isEmpty()) {
            return Map.of();
        }
        Map<Long, SysNotification> byId = new HashMap<>();
        for (SysNotification notification : notifications) {
            byId.put(notification.getId(), notification);
        }
        List<SysNotificationRecipient> recipients = recipientService.list(
                new LambdaQueryWrapper<SysNotificationRecipient>()
                        .in(SysNotificationRecipient::getNotificationId, byId.keySet()));
        Map<Long, ReceiptStats> result = new HashMap<>();
        for (SysNotificationRecipient recipient : recipients) {
            SysNotification notification = byId.get(recipient.getNotificationId());
            boolean read = Objects.equals(recipient.getReadStatus(), NotificationReadStatus.READ.getValue());
            boolean readWithin24h = read
                    && recipient.getReadTime() != null
                    && notification != null
                    && notification.getCreateTime() != null
                    && !recipient.getReadTime().isAfter(notification.getCreateTime().plusHours(24));
            ReceiptStats current = result.getOrDefault(recipient.getNotificationId(), ReceiptStats.EMPTY);
            result.put(
                    recipient.getNotificationId(),
                    new ReceiptStats(
                            current.readCount() + (read ? 1 : 0),
                            current.readWithin24hCount() + (readWithin24h ? 1 : 0)));
        }
        return result;
    }

    private static String normalizeCategory(String category) {
        return StringUtils.hasText(category) ? category.trim() : "notice";
    }

    private static String normalizePriority(String priority) {
        return StringUtils.hasText(priority) ? priority.trim() : "normal";
    }

    private static Double rate(long numerator, long denominator) {
        if (denominator <= 0) {
            return null;
        }
        return numerator / (double) denominator;
    }

    private record ReceiptStats(int readCount, int readWithin24hCount) {
        private static final ReceiptStats EMPTY = new ReceiptStats(0, 0);
    }
}
