package com.mtfm.deadman.system.domain.role;

import com.mtfm.deadman.system.service.AdminChangeLog;

import java.util.List;

/**
 * 角色操作审计能力。不写角色表，只把已发生的变更交给管理审计。
 */
public interface RoleAuditComponent {

    /**
     * 记录一条角色审计。变更列表为空时不落库。
     *
     * @param roleName 角色名称
     * @param roleCode 角色编码
     * @param action   动作说明
     * @param changes  变更明细
     */
    void record(String roleName, String roleCode, String action, List<AdminChangeLog.Change> changes);
}
