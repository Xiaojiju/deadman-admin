package com.mtfm.deadman.system.domain.user;

import com.mtfm.deadman.common.event.user.UserCreatedEvent;
import com.mtfm.deadman.common.event.user.UserCreationSource;
import com.mtfm.deadman.common.event.user.UserDeletedEvent;
import com.mtfm.deadman.common.event.user.UserUpdatedEvent;
import com.mtfm.deadman.common.spi.UserRoleAssignment;
import com.mtfm.deadman.system.aspect.ProtectSuperAdminUser;
import com.mtfm.deadman.system.models.request.user.CreateUserRequest;
import com.mtfm.deadman.system.models.request.user.UpdateUserRequest;
import com.mtfm.deadman.system.entity.UserBase;
import com.mtfm.deadman.system.service.UserAccountService;
import com.mtfm.deadman.system.service.UserBaseService;
import com.mtfm.deadman.system.service.UserPasswordService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 管理端用户维护场景：按固定顺序组合建档、组织、账号、密码和角色。
 * 字段怎么改、账号是否重复，由对应组件负责。
 */
@Service
@RequiredArgsConstructor
public class UserOperations {

    private final UserBaseService userBaseService;
    private final UserAccountService userAccountService;
    private final UserPasswordService userPasswordService;
    private final UserRoleAssignment userRoleAssignment;
    private final UserOrgBindComponent userOrgBindComponent;
    private final UserCacheFollowUp userCacheFollowUp;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * 新增用户。未指定角色时绑定默认 USER 角色。
     *
     * @param request 新增用户请求
     * @return 新建用户 ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createUser(CreateUserRequest request) {
        UserBase user = userBaseService.createActive(
                request.username(), request.nickname(), request.avatarFileId());
        userOrgBindComponent.bindForNewUser(
                user.getId(), request.departmentIds(), request.primaryDepartmentId(), request.positionBindings());
        userAccountService.createLoginAccount(user.getId(), request.username(), request.phone());
        userPasswordService.createPassword(user.getId(), request.password());
        if (request.roleIds() == null) {
            userRoleAssignment.assignDefaultUserRole(user.getId());
        } else {
            userRoleAssignment.assignUserRoles(user.getId(), request.roleIds());
        }
        eventPublisher.publishEvent(new UserCreatedEvent(user.getId(), UserCreationSource.ADMIN));
        return user.getId();
    }

    /**
     * 更新昵称、头像、状态、手机号、部门或职位。未出现的字段保持原值。
     *
     * @param userId  用户 ID
     * @param request 更新请求
     */
    @Transactional(rollbackFor = Exception.class)
    @ProtectSuperAdminUser(condition = "#request.status() != null && #request.status() == 0")
    public void updateUser(Long userId, UpdateUserRequest request) {
        UserBase user = userBaseService.requireById(userId);
        boolean baseChanged = userBaseService.applyProfile(
                user, request.nickname(), request.avatarFileId(), request.status());
        if (request.status() != null) {
            userAccountService.syncStatus(userId, request.status());
        }
        boolean departmentChanged = userOrgBindComponent.replaceDepartments(
                userId, request.departmentIds(), request.primaryDepartmentId());
        if (request.positionBindings() != null) {
            userOrgBindComponent.replacePositions(userId, request.positionBindings());
        }
        if (request.phone() != null) {
            userAccountService.bindOrUpdatePhone(userId, request.phone());
        }

        boolean anyChanged = baseChanged
                || departmentChanged
                || request.positionBindings() != null
                || request.phone() != null;
        if (anyChanged) {
            userCacheFollowUp.afterMutation(userId, user.getUserCode());
            eventPublisher.publishEvent(new UserUpdatedEvent(userId, departmentChanged));
        }
    }

    /**
     * 逻辑删除用户及全部关联数据。
     *
     * @param userId 用户 ID
     */
    @Transactional(rollbackFor = Exception.class)
    @ProtectSuperAdminUser
    public void deleteUser(Long userId) {
        UserBase user = userBaseService.requireById(userId);
        userRoleAssignment.removeAllUserRoles(userId);
        userOrgBindComponent.clear(userId);
        userAccountService.removeByUserId(userId);
        userPasswordService.removeByUserId(userId);
        userBaseService.deleteById(userId);
        userCacheFollowUp.afterMutation(userId, user.getUserCode());
        eventPublisher.publishEvent(new UserDeletedEvent(userId));
    }

    /**
     * 为用户分配角色（覆盖式）。
     *
     * @param userId  用户 ID
     * @param roleIds 角色 ID 列表
     */
    @Transactional(rollbackFor = Exception.class)
    @ProtectSuperAdminUser(condition = "@roleAssignmentGuard.wouldRemoveSuperAdmin(#userId, #roleIds)")
    public void assignUserRoles(Long userId, List<Long> roleIds) {
        userRoleAssignment.assignUserRoles(userId, roleIds);
    }

    /**
     * 管理端重置用户密码。
     *
     * @param userId      用户 ID
     * @param newPassword 新密码
     */
    @Transactional(rollbackFor = Exception.class)
    public void resetUserPassword(Long userId, String newPassword) {
        UserBase user = userBaseService.requireById(userId);
        userPasswordService.resetPassword(userId, newPassword);
        userCacheFollowUp.afterProfileWrite(user.getUserCode());
    }
}
