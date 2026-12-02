package com.mtfm.deadman.extension.workflow.spi;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.entity.FlowTask;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;

/**
 * 节点处理器 SPI：进入节点时执行；可选实现办结回调。
 */
public interface NodeHandler {

    /**
     * 支持的节点类型。
     *
     * @return 类型常量
     */
    String type();

    /**
     * 进入节点时执行。
     *
     * @param ctx 上下文
     * @return 推进结果
     */
    NodeOutcome execute(NodeContext ctx);

    /**
     * 人工任务办结后的节点策略（默认不支持）。
     *
     * @param ctx  节点上下文
     * @param task 已落库决策后的任务
     * @return 办结结果
     */
    default TaskOutcome onTaskCompleted(NodeContext ctx, FlowTask task) {
        throw new BusinessException(
                WorkflowErrorCodes.WORKFLOW_NODE_TYPE_UNSUPPORTED,
                "result.WORKFLOW_NODE_TYPE_UNSUPPORTED",
                "节点不支持任务办结：" + type(),
                type());
    }
}
