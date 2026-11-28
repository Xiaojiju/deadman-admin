package com.mtfm.deadman.system.domain.role;

import com.mtfm.deadman.system.service.AdminChangeLog;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * {@link RoleAuditComponent} 的默认实现，委托现有的管理变更日志。
 */
@Component
@RequiredArgsConstructor
public class DefaultRoleAuditComponent implements RoleAuditComponent {

    private final AdminChangeLog changeLog;

    @Override
    public void record(String roleName, String roleCode, String action, List<AdminChangeLog.Change> changes) {
        changeLog.record("role", roleName, roleCode, action, changes);
    }
}
