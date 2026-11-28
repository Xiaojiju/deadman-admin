package com.mtfm.deadman.notification.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 站内信发布状态。
 */
@Getter
@RequiredArgsConstructor
public enum NotificationStatus {

    /** 草稿，未投递 */
    DRAFT("draft"),
    /** 已发送并完成投递 */
    SENT("sent");

    private final String value;

    public static NotificationStatus fromValue(String value) {
        if (value == null || value.isBlank()) {
            return SENT;
        }
        for (NotificationStatus status : values()) {
            if (status.value.equalsIgnoreCase(value.trim())) {
                return status;
            }
        }
        throw new IllegalArgumentException("未知通知状态: " + value);
    }
}
