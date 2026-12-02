package com.mtfm.deadman.extension.workflow.runtime;

import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.mtfm.deadman.extension.workflow.entity.FlowDefNode;
import com.mtfm.deadman.extension.workflow.entity.FlowInstance;
import com.mtfm.deadman.extension.workflow.entity.FlowTask;
import com.mtfm.deadman.extension.workflow.spi.WorkflowEventListener;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 流程事件发布：事务提交后再通知监听器，避免监听器异常回滚审批。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WorkflowEventPublisher {

    private final List<WorkflowEventListener> eventListeners;

    /**
     * 任务创建事件（AFTER_COMMIT）。
     *
     * @param instance 实例
     * @param task     任务
     */
    public void taskCreated(FlowInstance instance, FlowTask task) {
        afterCommit(() -> {
            for (WorkflowEventListener listener : eventListeners) {
                safeRun(() -> listener.onTaskCreated(instance, task), "onTaskCreated");
            }
        });
    }

    /**
     * 任务完成事件（AFTER_COMMIT）。
     *
     * @param instance 实例
     * @param task     任务
     */
    public void taskCompleted(FlowInstance instance, FlowTask task) {
        afterCommit(() -> {
            for (WorkflowEventListener listener : eventListeners) {
                safeRun(() -> listener.onTaskCompleted(instance, task), "onTaskCompleted");
            }
        });
    }

    /**
     * 实例终态事件（AFTER_COMMIT）。
     *
     * @param instance 实例
     */
    public void instanceEnded(FlowInstance instance) {
        afterCommit(() -> {
            for (WorkflowEventListener listener : eventListeners) {
                safeRun(() -> listener.onInstanceEnded(instance), "onInstanceEnded");
            }
        });
    }

    /**
     * 服务永久失败事件（AFTER_COMMIT）。
     *
     * @param instance 实例
     * @param node     节点
     * @param error    错误
     */
    public void serviceFailed(FlowInstance instance, FlowDefNode node, String error) {
        afterCommit(() -> {
            for (WorkflowEventListener listener : eventListeners) {
                safeRun(() -> listener.onServiceFailed(instance, node, error), "onServiceFailed");
            }
        });
    }

    private static void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
            return;
        }
        action.run();
    }

    private static void safeRun(Runnable action, String hook) {
        try {
            action.run();
        } catch (RuntimeException ex) {
            log.warn("流程事件监听失败 hook={}, msg={}", hook, ex.getMessage());
        }
    }
}
