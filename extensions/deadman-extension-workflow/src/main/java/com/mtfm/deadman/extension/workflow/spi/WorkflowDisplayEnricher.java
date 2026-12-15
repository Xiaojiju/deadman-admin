package com.mtfm.deadman.extension.workflow.spi;

import java.util.Collection;
import java.util.Map;

/**
 * 流程展示补全 SPI；support/process 可基于 UserDisplayBridge / DepartmentDisplayBridge 实现。
 */
public interface WorkflowDisplayEnricher {

    /**
     * 批量查询用户昵称。
     *
     * @param userIds 用户 ID
     * @return 用户 ID → 昵称
     */
    Map<Long, String> nicknamesByIds(Collection<Long> userIds);

    /**
     * 批量查询部门名称。
     *
     * @param departmentIds 部门 ID
     * @return 部门 ID → 名称
     */
    Map<Long, String> departmentNamesByIds(Collection<Long> departmentIds);
}
