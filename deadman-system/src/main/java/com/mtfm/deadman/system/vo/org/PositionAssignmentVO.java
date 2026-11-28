package com.mtfm.deadman.system.vo.org;

import com.mtfm.deadman.system.enums.PositionDutyType;

import java.time.LocalDateTime;

/**
 * 职位在职人员分配项。
 *
 * @param userId         用户 ID
 * @param userCode       用户编码
 * @param nickname       昵称
 * @param avatarFileId   头像文件 ID
 * @param departmentName 主部门名称
 * @param dutyType       任职类型 PRIMARY/SECONDARY
 * @param effectiveAt    生效时间，空表示即刻
 * @param assignedAt     分配时间（关联创建时间）
 */
public record PositionAssignmentVO(
        Long userId,
        String userCode,
        String nickname,
        Long avatarFileId,
        String departmentName,
        PositionDutyType dutyType,
        LocalDateTime effectiveAt,
        LocalDateTime assignedAt) {
}
