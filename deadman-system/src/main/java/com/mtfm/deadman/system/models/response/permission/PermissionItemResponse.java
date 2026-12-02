package com.mtfm.deadman.system.models.response.permission;

/**
 * 权限码条目。
 * 
 * @param code  权限码，与 {@code @PreAuthorize("hasAuthority('...')")} 一致
 * @param label 权限码标签
 */
public record PermissionItemResponse(String code, String label) {
}
