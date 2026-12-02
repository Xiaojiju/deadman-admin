package com.mtfm.deadman.support.client.wechat.service;

import com.mtfm.deadman.common.enums.UserStatus;
import com.mtfm.deadman.component.client.auth.ClientLoginUser;
import com.mtfm.deadman.component.client.models.request.ClientRegisterRequest;
import com.mtfm.deadman.component.client.entity.ClientUserAccount;
import com.mtfm.deadman.component.client.entity.ClientUserBase;
import com.mtfm.deadman.component.client.service.ClientAuthCredentialsService;
import com.mtfm.deadman.component.client.service.ClientUserAccountService;
import com.mtfm.deadman.component.client.service.ClientUserPasswordService;
import com.mtfm.deadman.component.client.service.ClientUserService;
import com.mtfm.deadman.plugin.wechat.login.WechatLoginService;
import com.mtfm.deadman.plugin.wechat.login.credential.WechatLoginCredential;
import com.mtfm.deadman.plugin.wechat.login.session.WechatLoginSession;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Optional;

/**
 * 用户端微信会话认证：登录解析、已绑定用户认证、用户名密码认证、注册和 openid 绑定。
 * 小程序与网页场景只保留各自的 code 类型和绑定令牌。
 */
@Component
@RequiredArgsConstructor
public class ClientWechatSessionAuthenticator {

    private final WechatLoginService wechatLoginService;
    private final ClientUserAccountService clientUserAccountService;
    private final ClientUserService clientUserService;
    private final ClientUserPasswordService clientUserPasswordService;
    private final ClientAuthCredentialsService clientAuthCredentialsService;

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
     * 按微信 openid 查找已绑定的用户端账号。
     *
     * @param session 微信登录会话
     * @return 账号，未绑定时为 null
     */
    public ClientUserAccount findBoundAccount(WechatLoginSession session) {
        return clientUserAccountService.findByOAuth(session.oauthProvider(), session.openid());
    }

    /**
     * 把微信 openid 绑定到用户端用户。
     *
     * @param userId   用户 ID
     * @param provider OAuth 提供商
     * @param openid   微信 openid
     */
    public void bindOAuth(Long userId, String provider, String openid) {
        clientUserAccountService.bindOAuth(userId, provider, openid);
    }

    /**
     * 判断登录用户名是否已占用。完善资料注册时用来分配用户名。
     *
     * @param username 用户名
     * @return 是否已占用
     */
    public boolean existsUsername(String username) {
        return clientUserAccountService.existsUsername(username);
    }

    /**
     * 查询用户已绑定的小程序 openid。
     *
     * @param userId 用户 ID
     * @return 已绑定的 openid
     */
    public Optional<String> findMiniprogramOpenid(Long userId) {
        return clientUserAccountService.findMiniprogramOpenid(userId);
    }

    /**
     * 注册用户端账号。调用方处理用户名冲突等业务异常。
     *
     * @param request 注册请求
     * @return 新建用户
     */
    public ClientUserBase register(ClientRegisterRequest request) {
        return clientAuthCredentialsService.registerUser(request);
    }

    /**
     * 为已绑定账号签发用户端认证。
     *
     * @param oauthAccount OAuth 账号
     * @return 已认证令牌
     */
    public Authentication authenticateBoundUser(ClientUserAccount oauthAccount) {
        ClientUserBase userBase = clientUserService.requireById(oauthAccount.getUserId());
        if (userBase.getStatus() == null || userBase.getStatus() != UserStatus.ACTIVE.getValue()) {
            throw new DisabledException("用户已禁用");
        }
        ClientLoginUser loginUser = clientUserService.buildLoginUser(userBase, oauthAccount.getAccountIdentifier());
        return UsernamePasswordAuthenticationToken.authenticated(loginUser, null, loginUser.getAuthorities());
    }

    /**
     * 为刚注册或已确认的用户签发认证。
     *
     * @param userBase 用户
     * @param username 登录用户名
     * @return 已认证令牌
     */
    public Authentication authenticateUser(ClientUserBase userBase, String username) {
        ClientLoginUser loginUser = clientUserService.buildLoginUser(userBase, username);
        return UsernamePasswordAuthenticationToken.authenticated(loginUser, null, loginUser.getAuthorities());
    }

    /**
     * 校验用户端用户名密码并返回已认证令牌。
     *
     * @param username 用户名
     * @param password 密码
     * @return 已认证令牌
     */
    public Authentication authenticateByPassword(String username, String password) {
        if (!StringUtils.hasText(username) || !StringUtils.hasText(password)) {
            throw new BadCredentialsException("用户名或密码不能为空");
        }
        ClientUserAccount account = clientUserAccountService.findByUsername(username.trim());
        if (account == null) {
            throw new BadCredentialsException("用户名或密码错误");
        }
        ClientUserBase userBase = clientUserService.requireById(account.getUserId());
        if (userBase.getStatus() == null || userBase.getStatus() != UserStatus.ACTIVE.getValue()) {
            throw new DisabledException("用户已禁用");
        }
        try {
            if (!clientUserPasswordService.matches(userBase.getId(), password)) {
                throw new BadCredentialsException("用户名或密码错误");
            }
        } catch (RuntimeException ex) {
            throw new BadCredentialsException("用户名或密码错误", ex);
        }
        return authenticateUser(userBase, username.trim());
    }
}
