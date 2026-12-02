package com.mtfm.deadman.system.models.response.permission;

import java.util.List;

/**
 * 权限功能集及其下属权限码。展示字段来自元数据，没有元数据行时使用默认值。
 *
 * @param code        权限组编码
 * @param label       展示名称
 * @param icon        图标名，未配置时为 null
 * @param sortOrder   排序号，升序；无元数据时为 0
 * @param visible     是否展示；无元数据时为 true
 * @param permissions 权限项列表
 */
public record PermissionGroupResponse(
    String code,
    String label,
    String icon,
    Integer sortOrder,
    Boolean visible,
    List<PermissionItemResponse> permissions) {
}
