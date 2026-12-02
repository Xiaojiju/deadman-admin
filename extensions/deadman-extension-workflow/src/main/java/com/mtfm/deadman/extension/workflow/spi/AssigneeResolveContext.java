package com.mtfm.deadman.extension.workflow.spi;

import java.util.Collections;
import java.util.Map;

/**
 * 审批人解析上下文。
 *
 * @param starterUserId 发起人用户 ID
 * @param defKey        流程定义键
 * @param nodeCode      当前节点编码
 * @param formJson      发起表单快照 JSON（可空；兼容旧解析器）
 * @param vars          条件/业务变量（可空）
 */
public record AssigneeResolveContext(
        Long starterUserId,
        String defKey,
        String nodeCode,
        String formJson,
        Map<String, Object> vars) {

    /**
     * 兼容四参构造：vars 为空 Map。
     *
     * @param starterUserId 发起人
     * @param defKey        定义键
     * @param nodeCode      节点
     * @param formJson      表单
     */
    public AssigneeResolveContext(Long starterUserId, String defKey, String nodeCode, String formJson) {
        this(starterUserId, defKey, nodeCode, formJson, Collections.emptyMap());
    }
}
