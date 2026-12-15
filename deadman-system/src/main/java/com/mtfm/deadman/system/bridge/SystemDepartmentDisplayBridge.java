package com.mtfm.deadman.system.bridge;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import com.mtfm.deadman.common.spi.DepartmentDisplayBridge;
import com.mtfm.deadman.common.spi.DepartmentDisplaySummary;
import com.mtfm.deadman.system.domain.department.DepartmentOperations;
import com.mtfm.deadman.system.models.response.org.OrgRefResponse;

import lombok.RequiredArgsConstructor;

/**
 * 部门展示摘要的 system 侧实现：按 ID 批量组装编码与名称。
 */
@Component
@RequiredArgsConstructor
public class SystemDepartmentDisplayBridge implements DepartmentDisplayBridge {

    private final DepartmentOperations departmentOperations;

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<Long, DepartmentDisplaySummary> findSummariesByIds(Collection<Long> departmentIds) {
        if (CollectionUtils.isEmpty(departmentIds)) {
            return Collections.emptyMap();
        }
        List<Long> distinctIds = new ArrayList<>(new LinkedHashSet<>(departmentIds.stream()
                .filter(Objects::nonNull)
                .toList()));
        if (distinctIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, OrgRefResponse> refs = departmentOperations.loadDepartmentRefs(distinctIds);
        if (refs.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, DepartmentDisplaySummary> result = new LinkedHashMap<>();
        for (Map.Entry<Long, OrgRefResponse> entry : refs.entrySet()) {
            OrgRefResponse ref = entry.getValue();
            if (ref == null) {
                continue;
            }
            result.put(entry.getKey(), new DepartmentDisplaySummary(ref.id(), ref.code(), ref.name()));
        }
        return result;
    }
}
