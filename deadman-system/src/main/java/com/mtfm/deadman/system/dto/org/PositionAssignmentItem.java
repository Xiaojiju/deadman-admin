package com.mtfm.deadman.system.dto.org;

import com.mtfm.deadman.system.enums.PositionDutyType;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/**
 * 职位分配单项。
 *
 * @param userId      用户 ID
 * @param dutyType    任职类型，默认 PRIMARY
 * @param effectiveAt 生效时间，空表示即刻
 */
public record PositionAssignmentItem(
        @NotNull(message = "用户 ID 不能为空") Long userId,
        PositionDutyType dutyType,
        LocalDateTime effectiveAt) {
}
