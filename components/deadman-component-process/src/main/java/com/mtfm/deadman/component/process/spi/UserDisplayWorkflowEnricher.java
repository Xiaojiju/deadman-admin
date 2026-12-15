package com.mtfm.deadman.component.process.spi;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import com.mtfm.deadman.common.spi.DepartmentDisplayBridge;
import com.mtfm.deadman.common.spi.DepartmentDisplaySummary;
import com.mtfm.deadman.common.spi.UserDisplayBridge;
import com.mtfm.deadman.common.spi.UserDisplaySummary;
import com.mtfm.deadman.extension.workflow.spi.WorkflowDisplayEnricher;

import lombok.RequiredArgsConstructor;

/**
 * 基于 UserDisplayBridge / DepartmentDisplayBridge 按 ID 批量补全流程展示名。
 */
@Primary
@Component
@RequiredArgsConstructor
public class UserDisplayWorkflowEnricher implements WorkflowDisplayEnricher {

    private final UserDisplayBridge userDisplayBridge;
    private final DepartmentDisplayBridge departmentDisplayBridge;

    /**
     * 批量查询昵称。
     *
     * @param userIds 用户 ID
     * @return 用户 ID → 昵称
     */
    @Override
    public Map<Long, String> nicknamesByIds(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, UserDisplaySummary> summaries = userDisplayBridge.findSummariesByIds(userIds);
        if (summaries == null || summaries.isEmpty()) {
            return Collections.emptyMap();
        }
        return summaries.entrySet().stream()
                .filter(e -> e.getValue() != null && Objects.nonNull(e.getValue().nickname()))
                .collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().nickname(), (a, b) -> a));
    }

    /**
     * 批量查询部门名称。
     *
     * @param departmentIds 部门 ID
     * @return 部门 ID → 名称
     */
    @Override
    public Map<Long, String> departmentNamesByIds(Collection<Long> departmentIds) {
        if (departmentIds == null || departmentIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, DepartmentDisplaySummary> summaries =
                departmentDisplayBridge.findSummariesByIds(departmentIds);
        if (summaries == null || summaries.isEmpty()) {
            return Collections.emptyMap();
        }
        return summaries.entrySet().stream()
                .filter(e -> e.getValue() != null && Objects.nonNull(e.getValue().deptName()))
                .collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().deptName(), (a, b) -> a));
    }
}
