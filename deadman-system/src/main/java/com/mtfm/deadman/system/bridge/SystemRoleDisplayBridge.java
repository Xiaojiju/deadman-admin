package com.mtfm.deadman.system.bridge;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import com.mtfm.deadman.common.spi.RoleDisplayBridge;
import com.mtfm.deadman.common.spi.RoleDisplaySummary;
import com.mtfm.deadman.system.entity.SysRole;
import com.mtfm.deadman.system.service.SysRoleService;

import lombok.RequiredArgsConstructor;

/**
 * 角色展示摘要的 system 侧实现：按角色编码批量返回 ID / 编码 / 名称。
 */
@Component
@RequiredArgsConstructor
public class SystemRoleDisplayBridge implements RoleDisplayBridge {

    private final SysRoleService sysRoleService;

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, RoleDisplaySummary> findSummariesByCodes(Collection<String> roleCodes) {
        if (CollectionUtils.isEmpty(roleCodes)) {
            return Collections.emptyMap();
        }
        List<SysRole> roles = sysRoleService.listByCodes(roleCodes);
        if (roles.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, RoleDisplaySummary> result = new LinkedHashMap<>();
        for (SysRole role : roles) {
            if (role == null || !StringUtils.hasText(role.getRoleCode())) {
                continue;
            }
            result.put(
                    role.getRoleCode(),
                    new RoleDisplaySummary(role.getId(), role.getRoleCode(), role.getRoleName()));
        }
        return result;
    }
}
