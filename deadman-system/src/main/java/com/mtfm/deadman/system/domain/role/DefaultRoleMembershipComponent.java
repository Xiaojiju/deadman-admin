package com.mtfm.deadman.system.domain.role;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mtfm.deadman.common.constants.SysRoleCodes;
import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.common.result.ResultCode;
import com.mtfm.deadman.common.spi.UserAuthorityCache;
import com.mtfm.deadman.common.util.DedupUtils;
import com.mtfm.deadman.system.models.request.role.BatchRoleUsersRequest;
import com.mtfm.deadman.system.entity.SysRole;
import com.mtfm.deadman.system.entity.SysUserRole;
import com.mtfm.deadman.system.mapper.SysUserRoleMapper;
import com.mtfm.deadman.system.service.SysRoleService;
import com.mtfm.deadman.system.service.UserBaseService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * {@link RoleMembershipComponent} 的默认实现，同时作为 {@code UserRoleAssignment} 的唯一 Bean。
 */
@Component
@RequiredArgsConstructor
public class DefaultRoleMembershipComponent implements RoleMembershipComponent {

    private final SysRoleService sysRoleService;
    private final SysUserRoleMapper sysUserRoleMapper;
    private final UserBaseService userBaseService;
    private final UserAuthorityCache userAuthorityCache;

    @Override
    public boolean existsSuperAdminUser() {
        return sysUserRoleMapper.countUsersByRoleCode(SysRoleCodes.SUPER_ADMIN) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignSuperAdminRole(Long userId) {
        SysRole superAdmin = sysRoleService.requireActiveByCode(SysRoleCodes.SUPER_ADMIN);
        assignUserRoles(userId, List.of(superAdmin.getId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignDefaultUserRole(Long userId) {
        SysRole userRole = sysRoleService.requireActiveByCode(SysRoleCodes.USER);
        long exists = sysUserRoleMapper.selectCount(
                new LambdaQueryWrapper<SysUserRole>()
                        .eq(SysUserRole::getUserId, userId)
                        .eq(SysUserRole::getRoleId, userRole.getId()));
        if (exists == 0) {
            sysUserRoleMapper.insert(SysUserRole.builder().userId(userId).roleId(userRole.getId()).build());
        }
        userAuthorityCache.evictUserAuthorities(userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignUserRoles(Long userId, List<Long> roleIds) {
        userBaseService.requireById(userId);
        assertSuperAdminRolePreserved(userId, roleIds);
        List<SysRole> roles = DedupUtils.dedupeLongs(roleIds).stream()
                .map(sysRoleService::requireById)
                .toList();
        sysUserRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, userId));
        for (SysRole role : roles) {
            sysUserRoleMapper.insert(SysUserRole.builder().userId(userId).roleId(role.getId()).build());
        }
        userAuthorityCache.evictUserAuthorities(userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeAllUserRoles(Long userId) {
        sysUserRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, userId));
        userAuthorityCache.evictUserAuthorities(userId);
    }

    @Override
    public Map<Long, Long> countUsersByRole() {
        return sysUserRoleMapper.countUsersByRoles().stream()
                .collect(Collectors.toMap(SysUserRoleMapper.RoleUserCountRow::roleId,
                        SysUserRoleMapper.RoleUserCountRow::userCount));
    }

    @Override
    public void removeLinksByRole(Long roleId) {
        sysUserRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getRoleId, roleId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RoleUserBindResult addUsers(Long roleId, BatchRoleUsersRequest request) {
        SysRole role = sysRoleService.requireById(roleId);
        List<Long> userIds = normalizeUserIds(request == null ? null : request.userIds());
        if (userIds.isEmpty()) {
            return new RoleUserBindResult(role, List.of(), 0);
        }
        assertUsersExist(userIds);
        Set<Long> existing = sysUserRoleMapper.selectList(new LambdaQueryWrapper<SysUserRole>()
                        .eq(SysUserRole::getRoleId, roleId)
                        .in(SysUserRole::getUserId, userIds))
                .stream()
                .map(SysUserRole::getUserId)
                .collect(Collectors.toCollection(HashSet::new));
        List<Long> added = new ArrayList<>();
        for (Long userId : userIds) {
            if (existing.contains(userId)) {
                continue;
            }
            sysUserRoleMapper.insert(SysUserRole.builder().userId(userId).roleId(roleId).build());
            userAuthorityCache.evictUserAuthorities(userId);
            added.add(userId);
        }
        return new RoleUserBindResult(role, added, userIds.size());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RoleUserUnbindResult removeUsers(Long roleId, BatchRoleUsersRequest request) {
        SysRole role = sysRoleService.requireById(roleId);
        List<Long> userIds = normalizeUserIds(request == null ? null : request.userIds());
        if (userIds.isEmpty()) {
            return new RoleUserUnbindResult(role, List.of());
        }
        Set<Long> bound = sysUserRoleMapper.selectList(new LambdaQueryWrapper<SysUserRole>()
                        .eq(SysUserRole::getRoleId, roleId)
                        .in(SysUserRole::getUserId, userIds))
                .stream()
                .map(SysUserRole::getUserId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (bound.isEmpty()) {
            return new RoleUserUnbindResult(role, List.of());
        }
        assertSuperAdminNotEmptied(role, bound);
        sysUserRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>()
                .eq(SysUserRole::getRoleId, roleId)
                .in(SysUserRole::getUserId, bound));
        for (Long userId : bound) {
            userAuthorityCache.evictUserAuthorities(userId);
        }
        return new RoleUserUnbindResult(role, List.copyOf(bound));
    }

    private void assertSuperAdminRolePreserved(Long userId, List<Long> roleIds) {
        if (!sysUserRoleMapper.selectRoleCodesByUserId(userId).contains(SysRoleCodes.SUPER_ADMIN)) {
            return;
        }
        SysRole superAdmin = sysRoleService.findByCode(SysRoleCodes.SUPER_ADMIN);
        if (superAdmin == null || roleIds == null || !roleIds.contains(superAdmin.getId())) {
            throw new BusinessException(ResultCode.USER_SUPER_ADMIN_PROTECTED);
        }
    }

    private void assertSuperAdminNotEmptied(SysRole role, Set<Long> removingUserIds) {
        if (!SysRoleCodes.SUPER_ADMIN.equals(role.getRoleCode()) || CollectionUtils.isEmpty(removingUserIds)) {
            return;
        }
        long currentCount = sysUserRoleMapper.countUsersByRoleCode(SysRoleCodes.SUPER_ADMIN);
        long removingCount = removingUserIds.size();
        if (currentCount - removingCount <= 0) {
            throw new BusinessException(ResultCode.USER_SUPER_ADMIN_PROTECTED);
        }
    }

    private List<Long> normalizeUserIds(List<Long> userIds) {
        if (CollectionUtils.isEmpty(userIds)) {
            return List.of();
        }
        return userIds.stream().filter(Objects::nonNull).distinct().toList();
    }

    private void assertUsersExist(List<Long> userIds) {
        if (userIds.isEmpty()) {
            return;
        }
        long count = userBaseService.countByIds(userIds);
        if (count != userIds.size()) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }
    }
}
