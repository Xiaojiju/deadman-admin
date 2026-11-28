package com.mtfm.deadman.notification.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 发送站内信请求。
 *
 * @param title             标题
 * @param content           正文
 * @param targetType        目标类型：1-用户 2-部门 3-职位 4-全体
 * @param userIds           定向用户 ID 列表，targetType=1 时必填
 * @param departmentIds     部门 ID 列表，targetType=2 时必填
 * @param positionIds       职位 ID 列表，targetType=3 时必填
 * @param structuredContent 结构化正文，可空
 * @param category          消息类别：notice-公告，todo-待办；缺省为 notice
 * @param priority          紧急程度：normal-普通，urgent-紧急；缺省为 normal
 */
public record SendNotificationRequest(
        @NotBlank(message = "标题不能为空") @Size(max = 200, message = "标题最长 200 字符") String title,
        @NotBlank(message = "内容不能为空") String content,
        @NotNull(message = "目标类型不能为空") @Min(1) @Max(4) Integer targetType,
        List<Long> userIds,
        List<Long> departmentIds,
        List<Long> positionIds,
        @Size(max = 4_000_000) String structuredContent,
        @Pattern(regexp = "notice|todo", message = "消息类别须为 notice 或 todo") String category,
        @Pattern(regexp = "normal|urgent", message = "紧急程度须为 normal 或 urgent") String priority) {
}
