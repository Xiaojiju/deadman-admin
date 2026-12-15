package com.mtfm.deadman.extension.workflow.spi;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

/**
 * 默认展示补全：不查询用户昵称与部门名称。
 */
@Component
@ConditionalOnMissingBean(WorkflowDisplayEnricher.class)
public class NoOpWorkflowDisplayEnricher implements WorkflowDisplayEnricher {

    /**
     * 返回空 Map。
     *
     * @param userIds 用户 ID
     * @return 空 Map
     */
    @Override
    public Map<Long, String> nicknamesByIds(Collection<Long> userIds) {
        return Collections.emptyMap();
    }

    /**
     * 返回空 Map。
     *
     * @param departmentIds 部门 ID
     * @return 空 Map
     */
    @Override
    public Map<Long, String> departmentNamesByIds(Collection<Long> departmentIds) {
        return Collections.emptyMap();
    }
}
