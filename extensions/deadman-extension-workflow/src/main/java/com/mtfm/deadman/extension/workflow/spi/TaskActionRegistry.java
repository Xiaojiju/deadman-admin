package com.mtfm.deadman.extension.workflow.spi;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;

/**
 * 按动作码派发任务侧动作实现。
 */
@Component
@RequiredArgsConstructor
public class TaskActionRegistry {

    private final List<TaskAction> actions;
    private Map<String, TaskAction> byCode = Map.of();

    /**
     * 启动期校验动作码唯一。
     */
    @PostConstruct
    void indexUniqueActions() {
        Map<String, TaskAction> indexed = new HashMap<>();
        for (TaskAction candidate : actions) {
            if (candidate == null || !StringUtils.hasText(candidate.action())) {
                throw new IllegalStateException("TaskAction.action() 不能为空: " + candidate);
            }
            String code = candidate.action().trim().toUpperCase(Locale.ROOT);
            TaskAction previous = indexed.put(code, candidate);
            if (previous != null) {
                throw new IllegalStateException(
                        "重复的 TaskAction 码: " + code + " -> "
                                + previous.getClass().getName() + " / " + candidate.getClass().getName());
            }
        }
        this.byCode = Map.copyOf(indexed);
    }

    /**
     * 取得动作实现。
     *
     * @param action 动作码
     * @return 实现
     */
    public TaskAction of(String action) {
        if (!StringUtils.hasText(action)) {
            throw unsupported("空");
        }
        String normalized = action.trim().toUpperCase(Locale.ROOT);
        TaskAction found = byCode.get(normalized);
        if (found == null) {
            throw unsupported(action);
        }
        return found;
    }

    private static BusinessException unsupported(String detail) {
        return new BusinessException(
                WorkflowErrorCodes.WORKFLOW_TASK_ACTION_UNSUPPORTED,
                "result.WORKFLOW_TASK_ACTION_UNSUPPORTED",
                "不支持的任务动作：" + detail,
                detail);
    }
}
