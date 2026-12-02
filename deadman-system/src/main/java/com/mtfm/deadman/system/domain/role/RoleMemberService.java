package com.mtfm.deadman.system.domain.role;

import com.mtfm.deadman.system.models.request.role.BatchRoleUsersRequest;
import com.mtfm.deadman.system.service.AdminChangeLog;
import com.mtfm.deadman.system.models.response.role.RoleUserResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 角色成员场景：组合成员绑定、成员读模型和审计。不修改角色资料和权限点。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RoleMemberService {

    private final RoleMembershipComponent roleMembershipComponent;
    private final RoleMemberViewComponent roleMemberViewComponent;
    private final RoleAuditComponent roleAuditComponent;

    /**
     * 查询角色已绑定用户。
     *
     * @param roleId 角色 ID
     * @return 角色用户列表
     */
    public List<RoleUserResponse> listRoleUsers(Long roleId) {
        return roleMemberViewComponent.list(roleId);
    }

    /**
     * 向角色追加绑定用户。是否通知、是否写审计由请求决定。
     *
     * @param roleId  角色 ID
     * @param request 批量用户请求
     */
    @Transactional(rollbackFor = Exception.class)
    public void addUsersToRole(Long roleId, BatchRoleUsersRequest request) {
        RoleMembershipComponent.RoleUserBindResult result = roleMembershipComponent.addUsers(roleId, request);
        if (result.requested() == 0) {
            return;
        }
        boolean notify = request != null && Boolean.TRUE.equals(request.notifyUsers());
        boolean writeAudit = request != null && Boolean.TRUE.equals(request.writeAudit());
        List<Long> added = result.added();
        if (notify) {
            log.info("角色用户分配通知: roleId={}, added={}, skipped={}",
                    roleId, added, result.requested() - added.size());
        }
        if (writeAudit && !added.isEmpty()) {
            roleAuditComponent.record(result.role().getRoleName(), result.role().getRoleCode(), "绑定用户",
                    List.of(new AdminChangeLog.Change("added", String.valueOf(added.size()))));
            log.info("角色用户分配审计: roleId={}, added={}", roleId, added);
        } else if (!added.isEmpty()) {
            log.info("角色用户绑定完成: roleId={}, added={}, skipped={}",
                    roleId, added.size(), result.requested() - added.size());
        }
    }

    /**
     * 从角色批量解绑用户。是否通知、是否写审计由请求决定。
     *
     * @param roleId  角色 ID
     * @param request 批量用户请求
     */
    @Transactional(rollbackFor = Exception.class)
    public void removeUsersFromRole(Long roleId, BatchRoleUsersRequest request) {
        RoleMembershipComponent.RoleUserUnbindResult result = roleMembershipComponent.removeUsers(roleId, request);
        if (result.removed().isEmpty()) {
            return;
        }
        boolean notify = request != null && Boolean.TRUE.equals(request.notifyUsers());
        boolean writeAudit = request != null && Boolean.TRUE.equals(request.writeAudit());
        if (notify) {
            log.info("角色用户解绑通知: roleId={}, removed={}", roleId, result.removed());
        }
        if (writeAudit) {
            roleAuditComponent.record(result.role().getRoleName(), result.role().getRoleCode(), "解绑用户",
                    List.of(new AdminChangeLog.Change("removed", String.valueOf(result.removed().size()))));
            log.info("角色用户解绑审计: roleId={}, removed={}", roleId, result.removed());
        } else {
            log.info("角色用户解绑完成: roleId={}, removed={}", roleId, result.removed().size());
        }
    }
}
