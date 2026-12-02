package com.mtfm.deadman.extension.workflow.spi;

import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;

import lombok.RequiredArgsConstructor;

/**
 * 按节点类型派发处理器（与 {@link AssigneeResolverRegistry} 同构）。
 */
@Component
@RequiredArgsConstructor
public class NodeHandlerRegistry {

    private final List<NodeHandler> handlers;

    /**
     * 取得节点类型对应处理器。
     *
     * @param nodeType 节点类型
     * @return 处理器
     */
    public NodeHandler of(String nodeType) {
        if (!StringUtils.hasText(nodeType)) {
            throw unsupported("空");
        }
        String normalized = nodeType.trim().toUpperCase(Locale.ROOT);
        for (NodeHandler handler : handlers) {
            if (normalized.equalsIgnoreCase(handler.type())) {
                return handler;
            }
        }
        throw unsupported(nodeType);
    }

    private static BusinessException unsupported(String detail) {
        return new BusinessException(
                WorkflowErrorCodes.WORKFLOW_NODE_TYPE_UNSUPPORTED,
                "result.WORKFLOW_NODE_TYPE_UNSUPPORTED",
                "不支持的节点类型：" + detail,
                detail);
    }
}
