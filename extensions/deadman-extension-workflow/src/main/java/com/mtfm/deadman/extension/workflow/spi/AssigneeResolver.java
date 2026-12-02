package com.mtfm.deadman.extension.workflow.spi;

import java.util.List;

/**
 * 审批人解析 SPI。引擎按 assigneeType 选择支持该类型的解析器。
 */
public interface AssigneeResolver {

    /**
     * 是否支持该审批人类型。
     *
     * @param assigneeType 类型，如 USER / ROLE / MANAGER
     * @return 是否支持
     */
    boolean supports(String assigneeType);

    /**
     * 解析为办理人用户 ID 列表（P0 串行通常取第一人）。
     *
     * @param assigneeType 类型
     * @param assigneeRef  引用值
     * @param context      解析上下文
     * @return 用户 ID 列表，不可为空列表表示解析成功但无人
     */
    List<Long> resolve(String assigneeType, String assigneeRef, AssigneeResolveContext context);
}
