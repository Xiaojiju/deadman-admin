package com.mtfm.deadman.system.dto.org;

import com.mtfm.deadman.common.validation.UserStatusValue;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 创建部门请求。主管、电话、职责、编制可直接放在顶层，也可放在 details 中。
 *
 * @param parentId      上级部门 ID，null 表示根部门
 * @param deptCode      部门编码
 * @param deptName      部门名称
 * @param sortOrder     排序号，null 时默认为 0
 * @param status        状态：0-禁用，1-启用；null 时默认启用
 * @param managerUserId 主管/负责人用户 ID
 * @param phone         部门电话
 * @param description   职责说明
 * @param capacity      编制人数，由管理员录入，可空
 * @param details       兼容嵌套扩展资料，可空
 */
public record CreateDepartmentRequest(
        Long parentId,
        @NotBlank(message = "部门编码不能为空")
                @Pattern(regexp = "^[A-Z][A-Z0-9_]{1,63}$", message = "部门编码须为大写字母、数字或下划线，且以字母开头")
                String deptCode,
        @NotBlank(message = "部门名称不能为空") @Size(max = 128) String deptName,
        Integer sortOrder,
        @UserStatusValue Integer status,
        Long managerUserId,
        @Size(max = 32) String phone,
        @Size(max = 500) String description,
        @Min(0) @Max(10000) Integer capacity,
        @Valid DepartmentDetails details) {
}
