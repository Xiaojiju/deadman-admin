package com.mtfm.deadman.common.spi;

import java.util.Collection;
import java.util.Map;

/**
 * 部门展示摘要 SPI，由 system 模块实现；业务模块按 ID 批量补全部门名称时使用。
 */
public interface DepartmentDisplayBridge {

    /**
     * 按部门 ID 批量查询展示摘要；不存在或已删除的 ID 不会出现在结果中。
     *
     * @param departmentIds 部门 ID 集合，空集合返回空 Map
     * @return 部门 ID → 展示摘要
     */
    Map<Long, DepartmentDisplaySummary> findSummariesByIds(Collection<Long> departmentIds);
}
