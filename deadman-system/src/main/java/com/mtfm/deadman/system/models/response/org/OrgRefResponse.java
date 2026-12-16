package com.mtfm.deadman.system.models.response.org;

/**
 * 组织或角色等实体的简要引用（部门、职位、角色等）。
 *
 * @param id   主键
 * @param code 编码
 * @param name 名称
 */
public record OrgRefResponse(Long id, String code, String name) {
}
