package com.mtfm.deadman.plugin.file.models.request;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * 更新文件访问权限与安全策略。
 * <p>禁复制 / SIEM 策略已下线；{@code lockCopy}/{@code siemAudit} 仅为兼容旧客户端保留，可空并忽略。</p>
 *
 * @param accessLevel          访问密级 L1–L4（不得低于所属目录有效密级）
 * @param watermarkEnabled     是否启用动态水印
 * @param lockCopy             兼容字段，忽略
 * @param siemAudit            兼容字段，忽略
 * @param allowedDepartmentIds L3 指定部门 ID 列表（L3 时必填至少一个）
 * @param allowedRoleIds       L4 指定角色 ID 列表（L4 时必填至少一个）
 */
public record UpdateFilePolicyRequest(
        @NotBlank(message = "访问密级不能为空")
        @Pattern(regexp = "L[1-4]", message = "访问密级仅支持 L1–L4")
        String accessLevel,
        @NotNull(message = "水印开关不能为空") Boolean watermarkEnabled,
        Boolean lockCopy,
        Boolean siemAudit,
        List<Long> allowedDepartmentIds,
        List<Long> allowedRoleIds) {
}
