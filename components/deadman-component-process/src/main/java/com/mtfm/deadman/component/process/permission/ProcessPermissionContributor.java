package com.mtfm.deadman.component.process.permission;

import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.mtfm.deadman.common.permission.PermissionGroupDescriptor;
import com.mtfm.deadman.common.spi.PermissionContributor;

/**
 * 流程中心权限贡献者。
 */
@Component
@ConditionalOnClass(PermissionContributor.class)
@ConditionalOnProperty(prefix = "deadman.component.process", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ProcessPermissionContributor implements PermissionContributor {

    /**
     * 注册流程中心相关权限。
     *
     * @return 权限组列表
     */
    @Override
    public List<PermissionGroupDescriptor> contribute() {
        return ProcessPermissions.permissionGroups();
    }
}
