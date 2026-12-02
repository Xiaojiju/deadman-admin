package com.mtfm.deadman.component.process.archive;

import org.springframework.stereotype.Component;

import com.mtfm.deadman.extension.workflow.entity.FlowInstance;
import com.mtfm.deadman.component.process.service.WorkflowArchiveService;
import com.mtfm.deadman.extension.workflow.spi.WorkflowEventListener;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 高级能力：实例终态后自动归档（订阅 {@code onInstanceEnded}，不嵌入推进内核）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WorkflowArchiveOnEndedListener implements WorkflowEventListener {

    private final WorkflowArchiveService workflowArchiveService;

    /**
     * 终态提交后生成归档快照；失败仅打日志，可由运维补档接口补偿。
     *
     * @param instance 已终态实例
     */
    @Override
    public void onInstanceEnded(FlowInstance instance) {
        if (instance == null || instance.getId() == null) {
            return;
        }
        workflowArchiveService.archiveIfAbsent(instance.getId());
        log.debug("终态自动归档完成 instanceId={}", instance.getId());
    }
}
