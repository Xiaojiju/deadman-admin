package com.mtfm.deadman.component.process.spi;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import com.mtfm.deadman.common.spi.UserDisplayBridge;
import com.mtfm.deadman.common.spi.UserDisplaySummary;
import com.mtfm.deadman.extension.workflow.spi.WorkflowDisplayEnricher;

import lombok.RequiredArgsConstructor;

/**
 * 基于 UserDisplayBridge 补全流程列表中的用户昵称。
 */
@Primary
@Component
@RequiredArgsConstructor
public class UserDisplayWorkflowEnricher implements WorkflowDisplayEnricher {

    private final UserDisplayBridge userDisplayBridge;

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
}
