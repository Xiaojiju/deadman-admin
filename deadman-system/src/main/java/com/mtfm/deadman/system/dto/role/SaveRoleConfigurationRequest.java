package com.mtfm.deadman.system.dto.role;

import com.mtfm.deadman.common.validation.UserStatusValue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 角色配置页一次提交的资料与权限。
 * @param roleName 角色名称
 * @param description 角色说明
 * @param status 角色状态
 * @param permissionCodes 完整权限码列表，空列表表示清空
 */
public record SaveRoleConfigurationRequest(
        @NotBlank @Size(max = 64) String roleName,
        @Size(max = 256) String description,
        @UserStatusValue Integer status,
        @NotNull List<@NotBlank String> permissionCodes) {
}
