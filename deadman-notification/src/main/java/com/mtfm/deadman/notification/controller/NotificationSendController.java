package com.mtfm.deadman.notification.controller;

import com.mtfm.deadman.common.auth.AuthRealm;
import com.mtfm.deadman.common.auth.RequireAuth;
import com.mtfm.deadman.common.page.PageVO;
import com.mtfm.deadman.common.result.Result;
import com.mtfm.deadman.notification.dto.NotificationDraftPageQuery;
import com.mtfm.deadman.notification.dto.NotificationSentPageQuery;
import com.mtfm.deadman.notification.dto.SaveNotificationDraftRequest;
import com.mtfm.deadman.notification.dto.SendNotificationRequest;
import com.mtfm.deadman.notification.service.NotificationSendService;
import com.mtfm.deadman.notification.vo.NotificationDraftVO;
import com.mtfm.deadman.notification.vo.NotificationSendResultVO;
import com.mtfm.deadman.notification.vo.NotificationSentStatsVO;
import com.mtfm.deadman.notification.vo.NotificationSentVO;
import com.mtfm.deadman.security.LoginUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 站内信发送、草稿与管理端查询接口。
 */
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationSendController {

    private final NotificationSendService notificationSendService;

    /**
     * 发送站内信（定向 / 部门 / 职位 / 全体）。
     */
    @PostMapping("/send")
    @PreAuthorize("hasAuthority('notification:send')")
    @RequireAuth(AuthRealm.ADMIN)
    public Result<NotificationSendResultVO> send(
            @AuthenticationPrincipal LoginUser loginUser, @Valid @RequestBody SendNotificationRequest request) {
        return Result.ok(notificationSendService.send(loginUser.getUserId(), request));
    }

    /**
     * 新建草稿。
     */
    @PostMapping("/drafts")
    @PreAuthorize("hasAuthority('notification:send')")
    @RequireAuth(AuthRealm.ADMIN)
    public Result<NotificationDraftVO> createDraft(
            @AuthenticationPrincipal LoginUser loginUser,
            @Valid @RequestBody SaveNotificationDraftRequest request) {
        return Result.ok(notificationSendService.createDraft(loginUser.getUserId(), request));
    }

    /**
     * 更新草稿。
     */
    @PutMapping("/drafts/{id}")
    @PreAuthorize("hasAuthority('notification:send')")
    @RequireAuth(AuthRealm.ADMIN)
    public Result<NotificationDraftVO> updateDraft(
            @AuthenticationPrincipal LoginUser loginUser,
            @PathVariable("id") Long id,
            @Valid @RequestBody SaveNotificationDraftRequest request) {
        return Result.ok(notificationSendService.updateDraft(loginUser.getUserId(), id, request));
    }

    /**
     * 分页查询本人草稿箱。
     */
    @GetMapping("/drafts")
    @PreAuthorize("hasAuthority('notification:send')")
    @RequireAuth(AuthRealm.ADMIN)
    public Result<PageVO<NotificationDraftVO>> pageDrafts(
            @AuthenticationPrincipal LoginUser loginUser, @Valid NotificationDraftPageQuery query) {
        return Result.ok(notificationSendService.pageDrafts(loginUser.getUserId(), query));
    }

    /**
     * 草稿详情。
     */
    @GetMapping("/drafts/{id}")
    @PreAuthorize("hasAuthority('notification:send')")
    @RequireAuth(AuthRealm.ADMIN)
    public Result<NotificationDraftVO> getDraft(
            @AuthenticationPrincipal LoginUser loginUser, @PathVariable("id") Long id) {
        return Result.ok(notificationSendService.getDraft(loginUser.getUserId(), id));
    }

    /**
     * 删除草稿。
     */
    @DeleteMapping("/drafts/{id}")
    @PreAuthorize("hasAuthority('notification:send')")
    @RequireAuth(AuthRealm.ADMIN)
    public Result<Void> deleteDraft(
            @AuthenticationPrincipal LoginUser loginUser, @PathVariable("id") Long id) {
        notificationSendService.deleteDraft(loginUser.getUserId(), id);
        return Result.ok();
    }

    /**
     * 从草稿确认发送。
     */
    @PostMapping("/drafts/{id}/send")
    @PreAuthorize("hasAuthority('notification:send')")
    @RequireAuth(AuthRealm.ADMIN)
    public Result<NotificationSendResultVO> sendDraft(
            @AuthenticationPrincipal LoginUser loginUser,
            @PathVariable("id") Long id,
            @Valid @RequestBody SendNotificationRequest request) {
        return Result.ok(notificationSendService.sendDraft(loginUser.getUserId(), id, request));
    }

    /**
     * 分页查询已发送站内信。
     */
    @GetMapping("/sent")
    @PreAuthorize("hasAuthority('notification:sent:read')")
    public Result<PageVO<NotificationSentVO>> pageSent(@Valid NotificationSentPageQuery query) {
        return Result.ok(notificationSendService.pageSent(query));
    }

    /**
     * 已发送汇总指标。
     */
    @GetMapping("/sent/stats")
    @PreAuthorize("hasAuthority('notification:sent:read')")
    public Result<NotificationSentStatsVO> sentStats() {
        return Result.ok(notificationSendService.stats());
    }
}
