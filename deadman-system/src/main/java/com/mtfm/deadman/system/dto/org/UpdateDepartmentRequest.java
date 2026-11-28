package com.mtfm.deadman.system.dto.org;

import com.mtfm.deadman.common.validation.UserStatusValue;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * 更新部门请求（字段为 null 表示不修改）。
 *
 * @param parentId      上级部门 ID；不能为自身，也不能形成环
 * @param deptName      部门名称
 * @param sortOrder     排序号
 * @param status        状态：0-禁用，1-启用
 * @param managerUserId 主管/负责人用户 ID；0 表示清空
 * @param phone         部门电话；空字符串表示清空
 * @param description   职责说明
 * @param capacity      编制人数
 * @param details       兼容嵌套扩展资料，可空；与顶层字段同时传入时以顶层为准
 */
public record UpdateDepartmentRequest(
        Long parentId,
        @Size(max = 128) String deptName,
        Integer sortOrder,
        @UserStatusValue Integer status,
        Long managerUserId,
        @Size(max = 32) String phone,
        @Size(max = 500) String description,
        @Min(0) @Max(10000) Integer capacity,
        @Valid DepartmentDetails details) {
}
