package com.mtfm.deadman.support.wechat.service;

import com.mtfm.deadman.common.enums.UserStatus;
import com.mtfm.deadman.plugin.wechat.login.WechatLoginService;
import com.mtfm.deadman.plugin.wechat.login.credential.WechatLoginCredential;
import com.mtfm.deadman.plugin.wechat.login.session.WechatLoginSession;
import com.mtfm.deadman.security.LoginUser;
import com.mtfm.deadman.security.service.AuthPermissionService;
import com.mtfm.deadman.system.entity.UserAccount;
import com.mtfm.deadman.system.entity.UserBase;
import com.mtfm.deadman.system.service.UserAccountService;
import com.mtfm.deadman.system.service.UserBaseService;
import com.mtfm.deadman.system.service.UserPasswordService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 管理端微信会话认证：登录解析、已绑定用户认证、用户名密码认证和 openid 绑定。
 * 小程序与网页场景只保留各自的 code 类型和绑定令牌。
 */
@Component
@RequiredArgsConstructor
public class AdminWechatSessionAuthenticator {

    private final WechatLoginService wechatLoginService;
    private final UserAccountService userAccountService;
    private final UserBaseService userBaseService;
    private final UserPasswordService userPasswordService;
    private final AuthPermissionService authPermissionService;

    /**
     * 用微信临时凭证换登录会话。
     *
     * @param credential 小程序或网页凭证
     * @return 登录会话
     */
    public WechatLoginSession resolve(WechatLoginCredential credential) {
        return wechatLoginService.resolve(credential);
    }

    /**
     * 按微信 openid 查找已绑定的管理端账号。
     *
     * @param session 微信登录会话
     * @return 账号，未绑定时为 null
     */
    public UserAccount findBoundAccount(WechatLoginSession session) {
        return userAccountService.findByOAuth(session.oauthProvider(), session.openid());
    }

    /**
     * 把微信 openid 绑定到管理端用户。
     *
     * @param userId   用户 ID
     * @param provider OAuth 提供商
     * @param openid   微信 openid
     */
    public void bindOAuth(Long userId, String provider, String openid) {
        userAccountService.bindOAuth(userId, provider, openid);
    }

    /**
     * 为已绑定账号签发管理端认证。
     *
     * @param oauthAccount OAuth 账号
     * @return 已认证令牌
     */
    public Authentication authenticateBoundUser(UserAccount oauthAccount) {
        UserBase userBase = userBaseService.findById(oauthAccount.getUserId());
        if (userBase == null) {
            throw new BadCredentialsException("绑定的管理端用户不存在");
        }
        if (userBase.getStatus() == null || userBase.getStatus() != UserStatus.ACTIVE.getValue()) {
            throw new DisabledException("用户已禁用");
        }
        LoginUser loginUser = authPermissionService.buildLoginUser(userBase);
        return UsernamePasswordAuthenticationToken.authenticated(loginUser, null, loginUser.getAuthorities());
    }

    /**
     * 校验管理端用户名密码并返回已认证令牌。
     *
     * @param username 用户名
     * @param password 密码
     * @return 已认证令牌
     */
    public Authentication authenticateByPassword(String username, String password) {
        if (!StringUtils.hasText(username) || !StringUtils.hasText(password)) {
            throw new BadCredentialsException("用户名或密码不能为空");
        }
        UserAccount account = userAccountService.findByUsername(username.trim());
        if (account == null) {
            throw new BadCredentialsException("用户名或密码错误");
        }
        UserBase userBase = userBaseService.findById(account.getUserId());
        if (userBase == null) {
            throw new BadCredentialsException("用户名或密码错误");
        }
        if (userBase.getStatus() == null || userBase.getStatus() != UserStatus.ACTIVE.getValue()) {
            throw new DisabledException("用户已禁用");
        }
        try {
            if (!userPasswordService.matches(userBase.getId(), password)) {
                throw new BadCredentialsException("用户名或密码错误");
            }
        } catch (RuntimeException ex) {
            throw new BadCredentialsException("用户名或密码错误", ex);
        }
        LoginUser loginUser = authPermissionService.buildLoginUser(userBase);
        return UsernamePasswordAuthenticationToken.authenticated(loginUser, null, loginUser.getAuthorities());
    }
}
