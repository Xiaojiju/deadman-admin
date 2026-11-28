package com.mtfm.deadman.notification.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 保存站内信草稿。标题与受众可暂缺，发送时再校验。
 *
 * @param title             标题，可空（将存为「未命名草稿」）
 * @param content           Markdown 正文，可空
 * @param targetType        目标类型：1-用户 2-部门 3-职位 4-全体；缺省为 4
 * @param userIds           定向用户
 * @param departmentIds     部门
 * @param positionIds       职位
 * @param structuredContent 编排画布 JSON，可空
 * @param category          notice / todo
 * @param priority          normal / urgent
 */
public record SaveNotificationDraftRequest(
        @Size(max = 200, message = "标题最长 200 字符") String title,
        String content,
        @Min(1) @Max(4) Integer targetType,
        List<Long> userIds,
        List<Long> departmentIds,
        List<Long> positionIds,
        @Size(max = 4_000_000) String structuredContent,
        @Pattern(regexp = "notice|todo", message = "消息类别须为 notice 或 todo") String category,
        @Pattern(regexp = "normal|urgent", message = "紧急程度须为 normal 或 urgent") String priority) {
}
