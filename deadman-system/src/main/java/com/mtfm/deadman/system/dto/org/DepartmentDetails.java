package com.mtfm.deadman.system.dto.org;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 部门扩展资料。可嵌套在创建/更新请求的 details 中；与顶层扁平字段同时传入时，以扁平字段为准。
 *
 * @param kind          部门形态：department 或 group
 * @param category      部门分类
 * @param alias         简称
 * @param englishName   英文名
 * @param description   职责说明
 * @param capacity      编制人数
 * @param managerUserId 主管/负责人用户 ID；0 表示清空
 * @param phone         部门电话；空字符串表示清空
 */
public record DepartmentDetails(
        @Pattern(regexp = "department|group") String kind,
        @Size(max = 64) String category,
        @Size(max = 128) String alias,
        @Size(max = 128) String englishName,
        @Size(max = 500) String description,
        @Min(0) @Max(10000) Integer capacity,
        Long managerUserId,
        @Size(max = 32) String phone) {
}
