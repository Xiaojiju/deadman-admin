package com.mtfm.deadman.support.wechat.service;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.plugin.wechat.login.credential.WechatMiniprogramLoginCredential;
import com.mtfm.deadman.plugin.wechat.login.session.WechatLoginSession;
import com.mtfm.deadman.plugin.wechat.login.session.WechatMiniprogramLoginSession;
import com.mtfm.deadman.plugin.wechat.miniprogram.WechatMiniprogramConstants;
import com.mtfm.deadman.security.LoginUser;
import com.mtfm.deadman.support.wechat.auth.AdminWechatPendingBindAuthenticationToken;
import com.mtfm.deadman.support.wechat.auth.AdminWechatPendingBindPrincipal;
import com.mtfm.deadman.system.entity.UserAccount;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import com.mtfm.deadman.plugin.wechat.support.WechatErrorCodes;

/**
 * 管理端微信小程序登录与绑定。只保留小程序 code 和绑定令牌，认证交给会话认证器。
 */
@Service
@RequiredArgsConstructor
public class AdminWechatAuthService {

    private final AdminWechatSessionAuthenticator sessionAuthenticator;
    private final AdminWechatBindTokenStore bindTokenStore;

    /**
     * 使用 wx.login code 完成管理端微信登录：已绑定则直接认证，未绑定则返回待绑定令牌。
     *
     * @param code 微信临时登录凭证
     * @return 已认证令牌或待绑定令牌
     */
    public Authentication loginByWechatCode(String code) {
        if (!StringUtils.hasText(code)) {
            throw new BadCredentialsException("微信登录 code 不能为空");
        }
        WechatLoginSession session = sessionAuthenticator.resolve(new WechatMiniprogramLoginCredential(code.trim()));
        if (!(session instanceof WechatMiniprogramLoginSession miniprogramSession)) {
            throw new BadCredentialsException("微信登录会话类型不匹配");
        }
        UserAccount oauthAccount = sessionAuthenticator.findBoundAccount(session);
        if (oauthAccount != null) {
            return sessionAuthenticator.authenticateBoundUser(oauthAccount);
        }
        String bindToken = bindTokenStore.store(new AdminWechatPendingSession(
                miniprogramSession.openid(), miniprogramSession.sessionKey(), miniprogramSession.unionid()));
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
        AdminWechatPendingSession session;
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
        sessionAuthenticator.bindOAuth(
                loginUser.getUserId(), WechatMiniprogramConstants.OAUTH_PROVIDER, session.openid());
        return passwordAuth;
    }
}
