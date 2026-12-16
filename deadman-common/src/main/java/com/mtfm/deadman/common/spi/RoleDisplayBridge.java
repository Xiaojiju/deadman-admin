package com.mtfm.deadman.common.spi;

import java.util.Collection;
import java.util.Map;

/**
 * 角色展示摘要 SPI，由 system 模块实现；流程等业务按角色编码批量补全名称时使用。
 */
public interface RoleDisplayBridge {

    /**
     * 按角色编码批量查询展示摘要；不存在或已删除的编码不会出现在结果中。
     *
     * @param roleCodes 角色编码集合，空集合返回空 Map
     * @return 角色编码 → 展示摘要
     */
    Map<String, RoleDisplaySummary> findSummariesByCodes(Collection<String> roleCodes);
}
