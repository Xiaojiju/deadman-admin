package com.mtfm.deadman.common.spi;

import java.util.Collection;
import java.util.Map;

/**
 * 用户展示摘要 SPI，由 system 模块实现；业务模块批量补全发件人/操作人等信息时使用。
 */
public interface UserDisplayBridge {

    /**
     * 按用户 ID 批量查询展示摘要；不存在或已删除的 ID 不会出现在结果中。
     *
     * @param userIds 用户 ID 集合，空集合返回空 Map
     * @return 用户 ID → 展示摘要
     */
    Map<Long, UserDisplaySummary> findSummariesByIds(Collection<Long> userIds);
}
