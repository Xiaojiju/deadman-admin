package com.mtfm.deadman.system.domain.role;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mtfm.deadman.common.constants.SysRoleCodes;
import com.mtfm.deadman.common.enums.UserStatus;
import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.system.models.params.role.RolePageQuery;
import com.mtfm.deadman.system.models.request.role.CreateRoleRequest;
import com.mtfm.deadman.system.models.request.role.UpdateRoleRequest;
import com.mtfm.deadman.system.entity.SysRole;
import com.mtfm.deadman.system.service.SysRoleService;
import com.mtfm.deadman.system.support.SystemErrorCodes;
import com.mtfm.deadman.system.support.SystemMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Objects;

/**
 * 角色行底座：只维护角色表本身的增删改查与保留编码规则。
 */
@Service
@RequiredArgsConstructor
public class RoleCrudService {

    private final SysRoleService sysRoleService;

    /**
     * 按编码升序列出全部角色。
     *
     * @return 角色列表
     */
    public List<SysRole> listOrdered() {
        return sysRoleService.listOrdered();
    }

    /**
     * 分页查询角色。
     *
     * @param query 分页与筛选
     * @return 角色分页
     */
    public Page<SysRole> page(RolePageQuery query) {
        return sysRoleService.page(query);
    }

    /**
     * 按 ID 读取角色，不存在时抛出业务异常。
     *
     * @param roleId 角色 ID
     * @return 角色
     */
    public SysRole require(Long roleId) {
        return sysRoleService.requireById(roleId);
    }

    /**
     * 新建角色行。权限点由权限组件另行写入。
     *
     * @param request 创建请求
     * @return 已保存的角色
     */
    public SysRole create(CreateRoleRequest request) {
        assertCustomRoleCode(request.roleCode());
        if (sysRoleService.findByCode(request.roleCode()) != null) {
            throw SystemMessages.of(SystemErrorCodes.ROLE_CODE_EXISTS);
        }
        SysRole role = SysRole.builder()
                .roleCode(request.roleCode())
                .roleName(request.roleName())
                .description(request.description())
                .status(request.status() == null ? UserStatus.ACTIVE.getValue() : request.status())
                .systemBuiltin(0)
                .build();
        sysRoleService.insert(role);
        return role;
    }

    /**
     * 更新角色名称、描述和启停状态。系统内置角色不可停用。
     *
     * @param roleId  角色 ID
     * @param request 更新请求
     * @return 更新结果，供场景服务决定审计文案
     */
    public RoleUpdateResult update(Long roleId, UpdateRoleRequest request) {
        SysRole role = sysRoleService.requireById(roleId);
        Integer previousStatus = role.getStatus();
        String previousName = role.getRoleName();
        String previousDescription = role.getDescription();
        if (StringUtils.hasText(request.roleName())) {
            role.setRoleName(request.roleName());
        }
        if (request.description() != null) {
            role.setDescription(request.description());
        }
        if (request.status() != null) {
            if (sysRoleService.isSystemBuiltin(role) && request.status() != UserStatus.ACTIVE.getValue()) {
                throw SystemMessages.of(SystemErrorCodes.ROLE_SYSTEM_PROTECTED);
            }
            role.setStatus(request.status());
        }
        sysRoleService.update(role);
        boolean statusChanged = !Objects.equals(previousStatus, role.getStatus());
        boolean profileChanged = !Objects.equals(previousName, role.getRoleName())
                || !Objects.equals(previousDescription, role.getDescription());
        return new RoleUpdateResult(role, statusChanged, profileChanged);
    }

    /**
     * 删除角色行。系统内置角色不可删。权限点和成员绑定由对应组件清理。
     *
     * @param role 待删除角色
     */
    public void delete(SysRole role) {
        sysRoleService.assertDeletable(role);
        sysRoleService.deleteById(role.getId());
    }

    private void assertCustomRoleCode(String roleCode) {
        if (SysRoleCodes.SUPER_ADMIN.equals(roleCode) || SysRoleCodes.USER.equals(roleCode)) {
            throw new BusinessException(SystemErrorCodes.ROLE_SYSTEM_PROTECTED, "系统保留角色编码不可用于新建");
        }
    }

    /**
     * 角色资料更新结果。
     *
     * @param role           更新后的角色
     * @param statusChanged  启停状态是否变化
     * @param profileChanged 名称或描述是否变化
     */
    public record RoleUpdateResult(SysRole role, boolean statusChanged, boolean profileChanged) {
    }
}
