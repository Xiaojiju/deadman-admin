package com.mtfm.deadman.extension.workflow.spi;

import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;

import lombok.RequiredArgsConstructor;

/**
 * 按类型选择审批人解析器。
 */
@Component
@RequiredArgsConstructor
public class AssigneeResolverRegistry {

    private final List<AssigneeResolver> resolvers;

    /**
     * 解析办理人用户 ID 列表。
     *
     * @param assigneeType 类型
     * @param assigneeRef  引用
     * @param context      上下文
     * @return 用户 ID 列表
     */
    public List<Long> resolve(String assigneeType, String assigneeRef, AssigneeResolveContext context) {
        if (!StringUtils.hasText(assigneeType)) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_ASSIGNEE_TYPE_UNSUPPORTED,
                    "result.WORKFLOW_ASSIGNEE_TYPE_UNSUPPORTED",
                    "审批人类型暂不支持：空",
                    "空");
        }
        for (AssigneeResolver resolver : resolvers) {
            if (resolver.supports(assigneeType)) {
                List<Long> userIds = resolver.resolve(assigneeType, assigneeRef, context);
                if (userIds == null || userIds.isEmpty()) {
                    // 部门主管未配置：允许空结果，由审批节点自动跳过
                    if (WorkflowStatuses.ASSIGNEE_MANAGER.equalsIgnoreCase(assigneeType)) {
                        return List.of();
                    }
                    throw new BusinessException(
                            WorkflowErrorCodes.WORKFLOW_ASSIGNEE_RESOLVE_FAILED,
                            "result.WORKFLOW_ASSIGNEE_RESOLVE_FAILED",
                            "无法解析审批人：结果为空",
                            "结果为空");
                }
                return userIds;
            }
        }
        throw new BusinessException(
                WorkflowErrorCodes.WORKFLOW_ASSIGNEE_TYPE_UNSUPPORTED,
                "result.WORKFLOW_ASSIGNEE_TYPE_UNSUPPORTED",
                "审批人类型暂不支持：" + assigneeType,
                assigneeType);
    }
}
