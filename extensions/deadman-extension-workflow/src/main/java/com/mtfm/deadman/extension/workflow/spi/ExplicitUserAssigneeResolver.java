package com.mtfm.deadman.extension.workflow.spi;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;

/**
 * 显式用户审批人解析：assigneeRef 为用户 ID，支持逗号/空白分隔多人。
 */
@Component
@Order(100)
public class ExplicitUserAssigneeResolver implements AssigneeResolver {

    /**
     * 仅支持 USER。
     *
     * @param assigneeType 类型
     * @return 是否支持
     */
    @Override
    public boolean supports(String assigneeType) {
        return WorkflowStatuses.ASSIGNEE_USER.equalsIgnoreCase(assigneeType);
    }

    /**
     * 将 assigneeRef 解析为用户 ID 列表（去重保序）。
     *
     * @param assigneeType 类型
     * @param assigneeRef  用户 ID；多人可用逗号或空白分隔
     * @param context      上下文
     * @return 用户 ID 列表
     */
    @Override
    public List<Long> resolve(String assigneeType, String assigneeRef, AssigneeResolveContext context) {
        if (!StringUtils.hasText(assigneeRef)) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_ASSIGNEE_RESOLVE_FAILED,
                    "result.WORKFLOW_ASSIGNEE_RESOLVE_FAILED",
                    "无法解析审批人：引用为空",
                    "引用为空");
        }
        String[] parts = assigneeRef.trim().split("[,，\\s]+");
        Set<Long> unique = new LinkedHashSet<>();
        for (String part : parts) {
            if (!StringUtils.hasText(part)) {
                continue;
            }
            try {
                unique.add(Long.parseLong(part.trim()));
            } catch (NumberFormatException ex) {
                throw new BusinessException(
                        WorkflowErrorCodes.WORKFLOW_ASSIGNEE_RESOLVE_FAILED,
                        "result.WORKFLOW_ASSIGNEE_RESOLVE_FAILED",
                        "无法解析审批人：用户 ID 非法",
                        "用户 ID 非法");
            }
        }
        if (unique.isEmpty()) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_ASSIGNEE_RESOLVE_FAILED,
                    "result.WORKFLOW_ASSIGNEE_RESOLVE_FAILED",
                    "无法解析审批人：引用为空",
                    "引用为空");
        }
        return new ArrayList<>(unique);
    }
}
