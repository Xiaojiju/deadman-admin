package com.mtfm.deadman.extension.workflow.spi;

import com.mtfm.deadman.extension.workflow.entity.FlowDefNode;
import com.mtfm.deadman.extension.workflow.entity.FlowInstance;
import com.mtfm.deadman.extension.workflow.entity.FlowOutbox;

/**
 * 服务节点 HTTP 调用 SPI；由出站调度器在事务外/独立事务中调用。
 */
public interface WorkflowServiceInvoker {

    /**
     * 按出站记录执行 Webhook，返回响应体（可空）。
     *
     * @param instance 实例
     * @param node     SERVICE 节点
     * @param outbox   出站记录（含 url/body/timeout）
     * @return 响应体文本
     */
    String invoke(FlowInstance instance, FlowDefNode node, FlowOutbox outbox);
}
