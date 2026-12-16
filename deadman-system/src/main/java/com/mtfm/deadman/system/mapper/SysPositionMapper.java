package com.mtfm.deadman.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mtfm.deadman.system.entity.SysPosition;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 职位 Mapper。
 */
public interface SysPositionMapper extends BaseMapper<SysPosition> {

    /**
     * 按部门统计专属职位数量（不含全局职位）。
     *
     * @return 部门职位数量行
     */
    @Select("""
            SELECT department_id AS departmentId, COUNT(*) AS positionCount
            FROM sys_position
            WHERE is_deleted = 0 AND department_id IS NOT NULL
            GROUP BY department_id
            """)
    List<DepartmentPositionCountRow> countByDepartment();

    /**
     * 统计指定部门的专属职位数。
     *
     * @param departmentId 部门 ID
     * @return 职位数
     */
    @Select("""
            SELECT COUNT(*)
            FROM sys_position
            WHERE is_deleted = 0 AND department_id = #{departmentId}
            """)
    long countByDepartmentId(@Param("departmentId") Long departmentId);

    /**
     * 部门职位数量。
     *
     * @param departmentId 部门 ID
     * @param positionCount 职位数
     */
    record DepartmentPositionCountRow(Long departmentId, long positionCount) {
    }
}
