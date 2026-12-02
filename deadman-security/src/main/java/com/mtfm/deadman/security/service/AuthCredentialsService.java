package com.mtfm.deadman.security.service;

import com.mtfm.deadman.common.event.user.UserCreatedEvent;
import com.mtfm.deadman.common.event.user.UserCreationSource;
import com.mtfm.deadman.common.spi.UserRoleAssignment;
import com.mtfm.deadman.security.models.request.auth.ChangePasswordRequest;
import com.mtfm.deadman.security.models.request.auth.RegisterRequest;
import com.mtfm.deadman.security.models.response.auth.RegisterResultResponse;
import com.mtfm.deadman.system.entity.UserBase;
import com.mtfm.deadman.system.service.UserAccountService;
import com.mtfm.deadman.system.service.UserBaseService;
import com.mtfm.deadman.system.service.UserPasswordService;
import com.mtfm.deadman.system.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 认证凭证：注册、改密（令牌仅在登录成功后签发）。
 */
@Service
@RequiredArgsConstructor
public class AuthCredentialsService {

    private final UserService userService;
    private final UserBaseService userBaseService;
    private final UserAccountService userAccountService;
    private final UserPasswordService userPasswordService;
    private final UserRoleAssignment userRoleAssignment;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * 用户注册（不签发令牌，需登录后获取 Access/Refresh Token）。
     *
     * @param request 注册请求
     * @return 注册结果
     */
    @Transactional(rollbackFor = Exception.class)
    public RegisterResultResponse register(RegisterRequest request) {
        UserBase userBase = userBaseService.createActive(request.username(), request.nickname(), null);
        userAccountService.createLoginAccount(userBase.getId(), request.username(), null);
        userPasswordService.createPassword(userBase.getId(), request.password());
        userRoleAssignment.assignDefaultUserRole(userBase.getId());
        eventPublisher.publishEvent(new UserCreatedEvent(userBase.getId(), UserCreationSource.REGISTER));
        return new RegisterResultResponse(userBase.getUserCode(), userBase.getNickname());
    }

    /**
     * 修改当前用户密码。
     *
     * @param userId   用户 ID
     * @param userCode 用户编码（用于失效资料缓存）
     * @param request  原密码与新密码
     */
    @Transactional(rollbackFor = Exception.class)
    public void changePassword(Long userId, String userCode, ChangePasswordRequest request) {
        userPasswordService.changePassword(userId, request.oldPassword(), request.newPassword());
        userService.evictProfileCache(userCode);
    }

    /**
     * 启动引导：创建超级管理员账号（仅 SUPER_ADMIN 角色，不含默认 USER 角色）。
     *
     * @param username 登录用户名
     * @param password 初始密码
     * @param nickname 昵称，可为空
     * @return 对外 userCode
     */
    @Transactional(rollbackFor = Exception.class)
    public String bootstrapSuperAdmin(String username, String password, String nickname) {
        if (userAccountService.existsUsername(username)) {
            throw new IllegalStateException("引导创建失败，用户名已存在: " + username);
        }

        UserBase userBase = userBaseService.createActive(username, nickname, null);
        userAccountService.createLoginAccount(userBase.getId(), username, null);
        userPasswordService.createPassword(userBase.getId(), password);
        userRoleAssignment.assignSuperAdminRole(userBase.getId());
        eventPublisher.publishEvent(
                new UserCreatedEvent(userBase.getId(), UserCreationSource.BOOTSTRAP_SUPER_ADMIN));
        return userBase.getUserCode();
    }
}
