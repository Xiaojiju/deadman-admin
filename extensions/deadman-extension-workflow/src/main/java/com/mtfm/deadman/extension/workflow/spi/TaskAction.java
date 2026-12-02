package com.mtfm.deadman.extension.workflow.spi;

/**
 * 人工任务侧动作 SPI（转办 / 抄送 / 加签 / 已阅等），与节点推进解耦。
 */
public interface TaskAction {

    /**
     * 动作类型编码，见 {@link com.mtfm.deadman.extension.workflow.support.WorkflowStatuses#TASK_ACTION_TRANSFER} 等。
     *
     * @return 动作码
     */
    String action();

    /**
     * 执行动作。
     *
     * @param context 统一上下文
     * @return 密封结果
     */
    TaskActionResult execute(TaskActionContext context);
}
