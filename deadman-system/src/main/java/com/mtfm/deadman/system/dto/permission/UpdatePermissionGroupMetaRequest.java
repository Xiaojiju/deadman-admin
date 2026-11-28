package com.mtfm.deadman.system.dto.permission;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 更新权限组展示信息。不新增、修改或删除权限码。
 *
 * @param label     展示名称，空白时回退为注册表标签
 * @param icon      图标名，空白表示不指定图标
 * @param sortOrder 排序号，升序
 * @param visible   是否在目录中展示
 */
public record UpdatePermissionGroupMetaRequest(
        @Size(max = 128) String label,
        @Size(max = 64) String icon,
        Integer sortOrder,
        @NotNull(message = "是否展示不能为空") Boolean visible) {
}
