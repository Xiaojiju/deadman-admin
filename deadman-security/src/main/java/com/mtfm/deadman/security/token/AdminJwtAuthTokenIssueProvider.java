package com.mtfm.deadman.security.token;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.common.result.ResultCode;
import com.mtfm.deadman.core.config.properties.DeadmanProperties;
import com.mtfm.deadman.security.constants.AdminAuthConstants;
import com.mtfm.deadman.security.jwt.RealmJwtSupport;
import com.mtfm.deadman.system.entity.UserBase;
import com.mtfm.deadman.system.service.UserBaseService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * 管理端（ADMIN）JWT 双令牌签发 Provider。
 */
@Component
public class AdminJwtAuthTokenIssueProvider extends AbstractJwtAuthTokenIssueProvider {

    private final UserBaseService userBaseService;

    /**
     * @param deadmanProperties       管理端配置
     * @param redisTemplateProvider   Redis 模板（可选）
     * @param userBaseService         用户基础信息（刷新时加载用户）
     */
    public AdminJwtAuthTokenIssueProvider(
            DeadmanProperties deadmanProperties,
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            UserBaseService userBaseService) {
        super(RealmJwtSupport.create(buildSettings(deadmanProperties), redisTemplateProvider));
        this.userBaseService = userBaseService;
    }

    @Override
    protected AuthTokenSubject loadSubjectForRefresh(Long userId) {
        UserBase userBase = userBaseService.findById(userId);
        if (userBase == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }
        return new AuthTokenSubject(userBase.getId(), userBase.getUserCode(), userBase.getNickname());
    }

    private static RealmJwtSettings buildSettings(DeadmanProperties deadmanProperties) {
        DeadmanProperties.Jwt jwt = deadmanProperties.getJwt();
        return RealmJwtSettingsFactory.create(
                AdminAuthConstants.JWT_REALM,
                jwt.getSecret(),
                jwt.getAccessExpirationMs(),
                jwt.getExpirationMs(),
                jwt.getRefreshExpirationMs(),
                deadmanProperties.getSecurity().isMultiSessionEnabled(),
                AdminAuthConstants.SESSION_KEY_PREFIX,
                AdminAuthConstants.REFRESH_KEY_PREFIX,
                AdminAuthConstants.REFRESH_USER_INDEX_PREFIX,
                jwt.isRefreshCookieSecure(),
                AdminAuthConstants.REFRESH_TOKEN_PATH,
                AdminAuthConstants.REFRESH_TOKEN_COOKIE_NAME,
                "/api/auth");
    }
}
