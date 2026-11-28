package com.mtfm.deadman.support.wechat.service;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.plugin.wechat.login.credential.WechatWebLoginCredential;
import com.mtfm.deadman.plugin.wechat.login.session.WechatLoginSession;
import com.mtfm.deadman.plugin.wechat.login.session.WechatWebLoginSession;
import com.mtfm.deadman.plugin.wechat.support.WechatErrorCodes;
import com.mtfm.deadman.plugin.wechat.web.WechatWebConstants;
import com.mtfm.deadman.security.LoginUser;
import com.mtfm.deadman.support.wechat.auth.AdminWechatPendingBindAuthenticationToken;
import com.mtfm.deadman.support.wechat.auth.AdminWechatPendingBindPrincipal;
import com.mtfm.deadman.system.entity.UserAccount;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 管理端微信网页扫码登录与绑定。只保留网页 code 和绑定令牌，认证交给会话认证器。
 */
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "deadman.plugin.wechat-web", name = "enabled", havingValue = "true")
public class AdminWechatWebAuthService {

    private final AdminWechatSessionAuthenticator sessionAuthenticator;
    private final AdminWechatWebBindTokenStore bindTokenStore;

    /**
     * 使用网页授权 code 完成管理端微信登录：已绑定则直接认证，未绑定则返回待绑定令牌。
     *
     * @param code  微信授权临时凭证
     * @param state OAuth state
     * @return 已认证令牌或待绑定令牌
     */
    public Authentication loginByWechatWebCode(String code, String state) {
        if (!StringUtils.hasText(code)) {
            throw new BadCredentialsException("微信登录 code 不能为空");
        }
        WechatLoginSession session = sessionAuthenticator.resolve(new WechatWebLoginCredential(code.trim(), state));
        if (!(session instanceof WechatWebLoginSession webSession)) {
            throw new BadCredentialsException("微信登录会话类型不匹配");
        }
        UserAccount oauthAccount = sessionAuthenticator.findBoundAccount(session);
        if (oauthAccount != null) {
            return sessionAuthenticator.authenticateBoundUser(oauthAccount);
        }
        String bindToken = bindTokenStore.store(new AdminWechatWebPendingSession(
                webSession.openid(),
                webSession.unionid(),
                webSession.nickname(),
                webSession.avatarUrl()));
        long expiresIn = bindTokenStore.bindTokenExpiresInSeconds();
        return new AdminWechatPendingBindAuthenticationToken(new AdminWechatPendingBindPrincipal(bindToken, expiresIn));
    }

    /**
     * 使用用户名密码完成二次认证，并将微信 openid 绑定到该管理端用户。
     *
     * @param bindToken 待绑定临时令牌
     * @param username  管理端用户名
     * @param password  管理端密码
     * @return 已认证的管理端登录用户
     */
    @Transactional(rollbackFor = Exception.class)
    public Authentication bindAndAuthenticate(String bindToken, String username, String password) {
        AdminWechatWebPendingSession session;
        try {
            session = bindTokenStore.consume(bindToken);
        } catch (BusinessException ex) {
            if (ex.getCode() == WechatErrorCodes.WECHAT_BIND_TOKEN_INVALID) {
                throw new BadCredentialsException(ex.getMessage(), ex);
            }
            throw ex;
        }
        Authentication passwordAuth = sessionAuthenticator.authenticateByPassword(username, password);
        LoginUser loginUser = (LoginUser) passwordAuth.getPrincipal();
        sessionAuthenticator.bindOAuth(loginUser.getUserId(), WechatWebConstants.OAUTH_PROVIDER, session.openid());
        return passwordAuth;
    }
}
