package com.mtfm.deadman.system.models.response.org;

/**
 * 用户在部门下的职位绑定展示。
 *
 * @param department 部门引用
 * @param position   职位引用
 */
public record UserPositionBindingResponse(OrgRefResponse department, OrgRefResponse position) {
}
