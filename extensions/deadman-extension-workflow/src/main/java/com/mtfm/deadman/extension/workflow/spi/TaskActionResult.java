package com.mtfm.deadman.extension.workflow.spi;

import com.mtfm.deadman.extension.workflow.models.response.FlowTaskResponse;

/**
 * 任务动作统一返回（避免门面泛型强转）。
 */
public sealed interface TaskActionResult {

    /**
     * 返回实例 ID（转办 / 抄送 / 加签等）。
     *
     * @param instanceId 实例
     */
    record InstanceId(Long instanceId) implements TaskActionResult {
    }

    /**
     * 返回任务视图（如抄送已阅）。
     *
     * @param task 任务 VO
     */
    record TaskView(FlowTaskResponse task) implements TaskActionResult {
    }
}
