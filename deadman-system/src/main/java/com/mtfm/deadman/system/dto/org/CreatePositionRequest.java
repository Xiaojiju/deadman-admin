package com.mtfm.deadman.system.dto.org;

import com.mtfm.deadman.common.validation.UserStatusValue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 创建职位请求。
 *
 * @param departmentId 所属部门 ID，null 或与 globalScope=true 一并表示全局职位
 * @param positionCode 职位编码
 * @param positionName 职位名称
 * @param sortOrder    排序号，null 时默认为 0
 * @param status       状态：0-禁用，1-启用；null 时默认启用
 * @param grade        职级/职级序列，格式为 P/M/O/S + 1–9，例如 P3；空白表示不设置
 * @param capacity     编制人数，由管理员录入，可空
 * @param description  职责说明
 * @param globalScope  为 true 时强制作为全局职位（departmentId 记为 null）
 */
public record CreatePositionRequest(
        Long departmentId,
        @NotBlank(message = "职位编码不能为空")
                @Pattern(regexp = "^[A-Z][A-Z0-9_]{1,63}$", message = "职位编码须为大写字母、数字或下划线，且以字母开头")
                String positionCode,
        @NotBlank(message = "职位名称不能为空") @Size(max = 128) String positionName,
        Integer sortOrder,
        @UserStatusValue Integer status,
        @Pattern(regexp = "^$|^[PMOS][1-9]$", message = "职级须为 P/M/O/S 加 1 到 9，例如 P3") String grade,
        @Min(0) @Max(10000) Integer capacity,
        @Size(max = 300) String description,
        Boolean globalScope) {
}
