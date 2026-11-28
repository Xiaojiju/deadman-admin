package com.mtfm.deadman.system.domain.role;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mtfm.deadman.common.constants.SysRoleCodes;
import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.common.spi.PermissionCatalog;
import com.mtfm.deadman.common.spi.UserAuthorityCache;
import com.mtfm.deadman.common.util.DedupUtils;
import com.mtfm.deadman.system.entity.SysRole;
import com.mtfm.deadman.system.entity.SysRolePermission;
import com.mtfm.deadman.system.mapper.SysRolePermissionMapper;
import com.mtfm.deadman.system.service.SysRoleService;
import com.mtfm.deadman.system.support.SystemErrorCodes;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * {@link RolePermissionComponent} 的默认实现。
 */
@Component
@RequiredArgsConstructor
public class DefaultRolePermissionComponent implements RolePermissionComponent {

    private final SysRoleService sysRoleService;
    private final SysRolePermissionMapper sysRolePermissionMapper;
    private final PermissionCatalog permissionCatalog;
    private final UserAuthorityCache userAuthorityCache;

    @Override
    public Map<Long, Long> countByRole() {
        return sysRolePermissionMapper.selectList(new LambdaQueryWrapper<>()).stream()
                .collect(Collectors.groupingBy(SysRolePermission::getRoleId, Collectors.counting()));
    }

    @Override
    public long catalogSize() {
        return permissionCatalog.allPermissionCodes().size();
    }

    @Override
    public List<String> codesOf(SysRole role) {
        if (SysRoleCodes.SUPER_ADMIN.equals(role.getRoleCode())) {
            return permissionCatalog.allPermissionCodes().stream().sorted().toList();
        }
        return sysRolePermissionMapper.selectPermissionCodesByRoleId(role.getId());
    }

    @Override
    public List<PermissionChange> replace(Long roleId, List<String> permissionCodes) {
        SysRole role = sysRoleService.requireById(roleId);
        sysRoleService.assertPermissionAssignable(role);
        validate(permissionCodes);
        List<String> previous = codesOf(role);
        List<String> next = permissionCodes == null ? List.of() : permissionCodes;
        List<PermissionChange> changes = new ArrayList<>();
        next.stream().distinct().filter(code -> !previous.contains(code))
                .forEach(code -> changes.add(new PermissionChange("added", code)));
        previous.stream().filter(code -> !next.contains(code))
                .forEach(code -> changes.add(new PermissionChange("removed", code)));
        replaceRows(roleId, next);
        evictAll();
        return changes;
    }

    @Override
    public void write(Long roleId, List<String> permissionCodes) {
        validate(permissionCodes);
        replaceRows(roleId, permissionCodes);
        evictAll();
    }

    @Override
    public void clear(Long roleId) {
        sysRolePermissionMapper.delete(
                new LambdaQueryWrapper<SysRolePermission>().eq(SysRolePermission::getRoleId, roleId));
    }

    @Override
    public void evictAll() {
        userAuthorityCache.evictAllUserAuthorities();
    }

    private void replaceRows(Long roleId, List<String> permissionCodes) {
        sysRolePermissionMapper.delete(
                new LambdaQueryWrapper<SysRolePermission>().eq(SysRolePermission::getRoleId, roleId));
        for (String code : DedupUtils.dedupeStrings(permissionCodes)) {
            sysRolePermissionMapper.insert(
                    SysRolePermission.builder().roleId(roleId).permissionCode(code).build());
        }
    }

    private void validate(List<String> permissionCodes) {
        if (permissionCodes == null || permissionCodes.isEmpty()) {
            return;
        }
        Set<String> valid = permissionCatalog.allPermissionCodes();
        for (String code : permissionCodes) {
            if (!valid.contains(code)) {
                throw new BusinessException(SystemErrorCodes.PERMISSION_INVALID, "无效权限码: " + code);
            }
        }
    }
}
