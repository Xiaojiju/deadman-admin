package com.mtfm.deadman.common.spi;

/**
 * 跨模块部门展示摘要，供流程等业务按 ID 批量补全部门名称。
 *
 * @param departmentId 部门主键
 * @param deptCode     部门编码
 * @param deptName     部门名称
 */
public record DepartmentDisplaySummary(
        Long departmentId,
        String deptCode,
        String deptName) {
}
