package com.mtfm.deadman.system.dto.org;

import com.mtfm.deadman.common.validation.UserStatusValue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 更新职位请求（字段为 null 表示不修改）。
 *
 * @param departmentId 所属部门 ID
 * @param positionName 职位名称
 * @param sortOrder    排序号
 * @param status       状态：0-禁用，1-启用
 * @param grade        职级/职级序列，格式为 P/M/O/S + 1–9；空白表示清空，null 表示不修改
 * @param capacity     编制人数
 * @param description  职责说明
 * @param globalScope  为 true 时改为全局职位
 */
public record UpdatePositionRequest(
        Long departmentId,
        @Size(max = 128) String positionName,
        Integer sortOrder,
        @UserStatusValue Integer status,
        @Pattern(regexp = "^$|^[PMOS][1-9]$", message = "职级须为 P/M/O/S 加 1 到 9，例如 P3；留空表示清除") String grade,
        @Min(0) @Max(10000) Integer capacity,
        @Size(max = 300) String description,
        Boolean globalScope) {
}
