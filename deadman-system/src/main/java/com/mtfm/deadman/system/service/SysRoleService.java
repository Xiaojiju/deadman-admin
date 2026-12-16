package com.mtfm.deadman.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mtfm.deadman.common.constants.SysRoleCodes;
import com.mtfm.deadman.common.enums.UserStatus;
import com.mtfm.deadman.system.entity.SysRole;
import com.mtfm.deadman.system.mapper.SysRoleMapper;
import com.mtfm.deadman.system.models.params.role.RolePageQuery;
import com.mtfm.deadman.system.support.SystemErrorCodes;
import com.mtfm.deadman.system.support.SystemMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * 系统角色基础数据。只提供角色场景需要的读写，不暴露通用 CRUD。
 */
@Service
@RequiredArgsConstructor
public class SysRoleService {

    private final SysRoleMapper sysRoleMapper;

    /**
     * 按编码升序列出全部角色。
     *
     * @return 角色列表
     */
    public List<SysRole> listOrdered() {
        return sysRoleMapper.selectList(new LambdaQueryWrapper<SysRole>().orderByAsc(SysRole::getRoleCode));
    }

    /**
     * 分页查询角色摘要源数据。
     *
     * @param query 分页与筛选
     * @return 角色分页
     */
    public Page<SysRole> page(RolePageQuery query) {
        RolePageQuery safe = query == null ? new RolePageQuery() : query;
        LambdaQueryWrapper<SysRole> wrapper = new LambdaQueryWrapper<SysRole>()
                .orderByAsc(SysRole::getRoleCode);
        if (StringUtils.hasText(safe.getKeyword())) {
            String keyword = safe.getKeyword().trim();
            wrapper.and(w -> w.like(SysRole::getRoleCode, keyword)
                    .or()
                    .like(SysRole::getRoleName, keyword));
        }
        if (safe.getStatus() != null) {
            wrapper.eq(SysRole::getStatus, safe.getStatus());
        }
        return sysRoleMapper.selectPage(
                new Page<>(safe.resolvedCurrent(), safe.resolvedSize()), wrapper);
    }

    /**
     * 根据角色 ID 获取角色，不存在时抛出业务异常。
     *
     * @param roleId 角色 ID
     * @return 角色
     */
    public SysRole requireById(Long roleId) {
        SysRole role = sysRoleMapper.selectById(roleId);
        if (role == null) {
            throw SystemMessages.of(SystemErrorCodes.ROLE_NOT_FOUND);
        }
        return role;
    }

    /**
     * 根据角色编码获取角色，不存在时抛出业务异常。
     *
     * @param roleCode 角色编码
     * @return 角色
     */
    public SysRole requireByCode(String roleCode) {
        SysRole role = findByCode(roleCode);
        if (role == null) {
            throw SystemMessages.of(SystemErrorCodes.ROLE_NOT_FOUND);
        }
        return role;
    }

    /**
     * 断言角色可删除。
     *
     * @param role 角色
     */
    public void assertDeletable(SysRole role) {
        if (role.getSystemBuiltin() != null && role.getSystemBuiltin() == 1) {
            throw SystemMessages.of(SystemErrorCodes.ROLE_SYSTEM_PROTECTED);
        }
    }

    /**
     * 断言角色可分配权限。
     *
     * @param role 角色
     */
    public void assertPermissionAssignable(SysRole role) {
        if (SysRoleCodes.SUPER_ADMIN.equals(role.getRoleCode())) {
            throw SystemMessages.of(SystemErrorCodes.ROLE_SUPER_ADMIN_PROTECTED);
        }
    }

    /**
     * 判断角色是否为系统内置角色。
     *
     * @param role 角色
     * @return 是否为系统内置角色
     */
    public boolean isSystemBuiltin(SysRole role) {
        return role.getSystemBuiltin() != null && role.getSystemBuiltin() == 1;
    }

    /**
     * 根据角色编码获取角色，不存在时返回 null。
     *
     * @param roleCode 角色编码
     * @return 角色
     */
    public SysRole findByCode(String roleCode) {
        return sysRoleMapper.selectOne(new LambdaQueryWrapper<SysRole>().eq(SysRole::getRoleCode, roleCode));
    }

    /**
     * 按角色编码批量查询（保序不保证）。
     *
     * @param roleCodes 角色编码集合
     * @return 命中的角色列表
     */
    public List<SysRole> listByCodes(Collection<String> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> codes = roleCodes.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(StringUtils::hasText)
                .distinct()
                .toList();
        if (codes.isEmpty()) {
            return Collections.emptyList();
        }
        return sysRoleMapper.selectList(new LambdaQueryWrapper<SysRole>().in(SysRole::getRoleCode, codes));
    }

    /**
     * 根据角色编码获取启用中的角色。
     *
     * @param roleCode 角色编码
     * @return 角色
     */
    public SysRole requireActiveByCode(String roleCode) {
        SysRole role = requireByCode(roleCode);
        if (role.getStatus() == null || role.getStatus() != UserStatus.ACTIVE.getValue()) {
            throw SystemMessages.of(SystemErrorCodes.ROLE_NOT_FOUND);
        }
        return role;
    }

    /**
     * 插入角色。
     *
     * @param role 角色
     */
    public void insert(SysRole role) {
        sysRoleMapper.insert(role);
    }

    /**
     * 按主键更新角色。
     *
     * @param role 角色
     */
    public void update(SysRole role) {
        sysRoleMapper.updateById(role);
    }

    /**
     * 逻辑删除角色。
     *
     * @param roleId 角色 ID
     */
    public void deleteById(Long roleId) {
        sysRoleMapper.deleteById(roleId);
    }
}
