package com.mtfm.deadman.extension.workflow.spi;

import com.mtfm.deadman.extension.workflow.entity.FlowDefNode;
import com.mtfm.deadman.extension.workflow.entity.FlowInstance;
import com.mtfm.deadman.extension.workflow.entity.FlowTask;

/**
 * 流程运行时事件监听（可选多实现；P0 默认可为空）。
 */
public interface WorkflowEventListener {

    /**
     * 任务创建后回调。
     *
     * @param instance 实例
     * @param task     新任务
     */
    default void onTaskCreated(FlowInstance instance, FlowTask task) {
    }

    /**
     * 任务完成后回调。
     *
     * @param instance 实例
     * @param task     已办任务
     */
    default void onTaskCompleted(FlowInstance instance, FlowTask task) {
    }

    /**
     * 实例到达终态后回调。
     *
     * @param instance 实例
     */
    default void onInstanceEnded(FlowInstance instance) {
    }

    /**
     * 服务出站永久失败后回调（告警接入点）。
     *
     * @param instance 实例
     * @param node     节点（可空）
     * @param error    错误摘要
     */
    default void onServiceFailed(FlowInstance instance, FlowDefNode node, String error) {
    }
}
