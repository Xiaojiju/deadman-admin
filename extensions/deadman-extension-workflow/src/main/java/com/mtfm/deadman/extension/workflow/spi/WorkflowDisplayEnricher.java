package com.mtfm.deadman.extension.workflow.spi;

import java.util.Collection;
import java.util.Map;

/**
 * 用户展示名补全 SPI；support 模块可基于 UserDisplayBridge 实现。
 */
public interface WorkflowDisplayEnricher {

    /**
     * 批量查询用户昵称。
     *
     * @param userIds 用户 ID
     * @return 用户 ID → 昵称
     */
    Map<Long, String> nicknamesByIds(Collection<Long> userIds);
}
