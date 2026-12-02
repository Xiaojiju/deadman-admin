package com.mtfm.deadman.support.client.wechat.service;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.common.result.ResultCode;
import com.mtfm.deadman.component.client.auth.ClientLoginUser;
import com.mtfm.deadman.component.client.models.request.ClientRegisterRequest;
import com.mtfm.deadman.component.client.entity.ClientUserAccount;
import com.mtfm.deadman.component.client.entity.ClientUserBase;
import com.mtfm.deadman.plugin.wechat.login.credential.WechatWebLoginCredential;
import com.mtfm.deadman.plugin.wechat.login.session.WechatLoginSession;
import com.mtfm.deadman.plugin.wechat.login.session.WechatWebLoginSession;
import com.mtfm.deadman.plugin.wechat.support.WechatErrorCodes;
import com.mtfm.deadman.plugin.wechat.web.WechatWebConstants;
import com.mtfm.deadman.support.client.wechat.auth.ClientWechatPendingBindAuthenticationToken;
import com.mtfm.deadman.support.client.wechat.auth.ClientWechatPendingBindPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 用户端微信网页扫码登录与绑定。只保留网页 code 和绑定令牌，认证交给会话认证器。
 */
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "deadman.plugin.wechat-web", name = "enabled", havingValue = "true")
public class ClientWechatWebAuthService {

    private final ClientWechatSessionAuthenticator sessionAuthenticator;
    private final ClientWechatWebBindTokenStore bindTokenStore;

    /**
     * 使用网页授权 code 完成用户端微信登录：已绑定则直接认证，未绑定则返回待绑定令牌。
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
        ClientUserAccount oauthAccount = sessionAuthenticator.findBoundAccount(session);
        if (oauthAccount != null) {
            return sessionAuthenticator.authenticateBoundUser(oauthAccount);
        }
        String bindToken = bindTokenStore.store(new ClientWechatWebPendingSession(
                webSession.openid(),
                webSession.unionid(),
                webSession.nickname(),
                webSession.avatarUrl()));
        long expiresIn = bindTokenStore.bindTokenExpiresInSeconds();
        return new ClientWechatPendingBindAuthenticationToken(
                new ClientWechatPendingBindPrincipal(bindToken, expiresIn));
    }

    /**
     * 使用用户名密码完成二次认证，并将微信 openid 绑定到该用户端用户。
     *
     * @param bindToken 待绑定临时令牌
     * @param username  用户端用户名
     * @param password  用户端密码
     * @return 已认证的用户端登录用户
     */
    @Transactional(rollbackFor = Exception.class)
    public Authentication bindAndAuthenticate(String bindToken, String username, String password) {
        ClientWechatWebPendingSession session = consumeBindSession(bindToken);
        Authentication passwordAuth = sessionAuthenticator.authenticateByPassword(username, password);
        ClientLoginUser loginUser = (ClientLoginUser) passwordAuth.getPrincipal();
        sessionAuthenticator.bindOAuth(loginUser.getUserId(), WechatWebConstants.OAUTH_PROVIDER, session.openid());
        return passwordAuth;
    }

    /**
     * 使用 bindToken 注册新用户、绑定微信 openid 并返回已认证令牌。
     *
     * @param bindToken    待绑定临时令牌
     * @param username     登录用户名
     * @param password     密码
     * @param nickname     昵称，可为空
     * @param avatarFileId 头像文件 ID，可为空
     * @param phone        手机号，可为空
     * @param inviteCode   推广码，可为空
     * @return 已认证的用户端登录用户
     */
    @Transactional(rollbackFor = Exception.class)
    public Authentication registerAndBind(String bindToken, String username, String password, String nickname,
            Long avatarFileId, String phone, String inviteCode) {
        ClientWechatWebPendingSession session = consumeBindSession(bindToken);
        String resolvedNickname = StringUtils.hasText(nickname) ? nickname.trim() : session.nickname();
        ClientUserBase userBase;
        try {
            userBase = sessionAuthenticator.register(new ClientRegisterRequest(
                    username.trim(), password, resolvedNickname, avatarFileId, phone, inviteCode));
        } catch (BusinessException ex) {
            if (ex.getCode() == ResultCode.ACCOUNT_EXISTS.getCode()) {
                throw new BadCredentialsException("用户名已存在", ex);
            }
            throw ex;
        }
        sessionAuthenticator.bindOAuth(userBase.getId(), WechatWebConstants.OAUTH_PROVIDER, session.openid());
        return sessionAuthenticator.authenticateUser(userBase, username.trim());
    }

    private ClientWechatWebPendingSession consumeBindSession(String bindToken) {
        try {
            return bindTokenStore.consume(bindToken);
        } catch (BusinessException ex) {
            if (ex.getCode() == WechatErrorCodes.WECHAT_BIND_TOKEN_INVALID) {
                throw new BadCredentialsException(ex.getMessage(), ex);
            }
            throw ex;
        }
    }
}
