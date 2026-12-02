package com.mtfm.deadman.security.controller;

import com.mtfm.deadman.common.auth.AuthRealm;
import com.mtfm.deadman.common.auth.RequireAuth;
import com.mtfm.deadman.common.result.Result;
import com.mtfm.deadman.security.LoginUser;
import com.mtfm.deadman.security.models.request.auth.ChangePasswordRequest;
import com.mtfm.deadman.security.models.request.auth.RegisterRequest;
import com.mtfm.deadman.security.service.AuthCredentialsService;
import com.mtfm.deadman.security.service.AuthPermissionService;
import com.mtfm.deadman.security.models.response.auth.RegisterResultResponse;
import com.mtfm.deadman.security.models.response.auth.UserAuthorityResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口：注册、修改密码、获取当前用户权限。
 * <p>
 * 登录由
 * {@link com.mtfm.deadman.security.authentication.provider.AdminPasswordLoginProvider}
 * 的 Filter 处理。
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthCredentialsService authCredentialsService;
    private final AuthPermissionService authPermissionService;

    /**
     * 注册
     *
     * @param request 注册请求
     * @return 注册结果（不含令牌）
     */
    @PostMapping("/register")
    public Result<RegisterResultResponse> register(@Valid @RequestBody RegisterRequest request) {
        return Result.ok(authCredentialsService.register(request));
    }

    /**
     * 获取当前用户权限
     * 
     * @param loginUser 登录用户
     * @return 用户权限
     */
    @GetMapping("/permissions")
    @PreAuthorize("hasAuthority('auth:permissions:read')")
    @RequireAuth(AuthRealm.ADMIN)
    public Result<UserAuthorityResponse> currentPermissions(@AuthenticationPrincipal LoginUser loginUser) {
        return Result.ok(authPermissionService.getUserAuthority(loginUser.getUserId()));
    }

    /**
     * 修改密码
     * 
     * @param loginUser 登录用户
     * @param request   修改密码请求
     * @return 修改密码结果
     */
    @PutMapping("/password")
    @PreAuthorize("hasAuthority('auth:password:change')")
    @RequireAuth(AuthRealm.ADMIN)
    public Result<Void> changePassword(
            @AuthenticationPrincipal LoginUser loginUser, @Valid @RequestBody ChangePasswordRequest request) {
        authCredentialsService.changePassword(loginUser.getUserId(), loginUser.getUserCode(), request);
        return Result.ok();
    }
}
