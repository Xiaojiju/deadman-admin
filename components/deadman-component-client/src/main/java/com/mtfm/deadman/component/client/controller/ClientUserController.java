package com.mtfm.deadman.component.client.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mtfm.deadman.common.auth.AuthRealm;
import com.mtfm.deadman.common.auth.RequireAuth;
import com.mtfm.deadman.common.result.Result;
import com.mtfm.deadman.component.client.auth.ClientLoginUser;
import com.mtfm.deadman.component.client.models.request.UpdateClientUserProfileRequest;
import com.mtfm.deadman.component.client.service.ClientUserService;
import com.mtfm.deadman.component.client.models.response.ClientUserProfileResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * 用户端当前用户接口。
 */
@RestController
@RequestMapping("/client/api/users/me")
@RequiredArgsConstructor
public class ClientUserController {

    private final ClientUserService clientUserService;

    /**
     * 获取当前用户资料。
     *
     * @param loginUser 当前登录用户
     * @return 用户资料
     */
    @GetMapping
    @RequireAuth(AuthRealm.CLIENT)
    public Result<ClientUserProfileResponse> currentProfile(@AuthenticationPrincipal ClientLoginUser loginUser) {
        return Result.ok(clientUserService.getProfileByUserCode(loginUser.getUserCode()));
    }

    /**
     * 更新当前用户本人资料（昵称、头像；未传字段不修改）。
     *
     * @param loginUser 当前登录用户
     * @param request   更新请求
     * @return 更新后的用户资料
     */
    @PutMapping
    @RequireAuth(AuthRealm.CLIENT)
    public Result<ClientUserProfileResponse> updateMyProfile(@AuthenticationPrincipal ClientLoginUser loginUser,
            @Valid @RequestBody UpdateClientUserProfileRequest request) {
        return Result.ok(clientUserService.updateMyProfile(loginUser.getUserId(), request));
    }
}
