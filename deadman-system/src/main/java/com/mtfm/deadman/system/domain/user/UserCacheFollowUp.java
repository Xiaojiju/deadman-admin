package com.mtfm.deadman.system.domain.user;

import com.mtfm.deadman.common.spi.UserAuthorityCache;
import com.mtfm.deadman.system.service.UserProfileCache;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 用户写操作之后的缓存一致性：权限缓存与资料缓存一起失效。
 * 一次维护可能同时改资料、账号和组织，失效放在场景写完之后，而不是某一个组件内部。
 */
@Component
@RequiredArgsConstructor
public class UserCacheFollowUp {

    private final UserAuthorityCache userAuthorityCache;
    private final UserProfileCache userProfileCache;

    /**
     * 用户资料或组织发生变化后，失效该用户的权限缓存和资料缓存。
     *
     * @param userId   用户 ID
     * @param userCode 用户编码，空白时只失效权限缓存
     */
    public void afterMutation(Long userId, String userCode) {
        userAuthorityCache.evictUserAuthorities(userId);
        afterProfileWrite(userCode);
    }

    /**
     * 仅资料展示字段变化时失效资料缓存，不触碰权限缓存。
     *
     * @param userCode 用户编码
     */
    public void afterProfileWrite(String userCode) {
        if (StringUtils.hasText(userCode)) {
            userProfileCache.evict(userCode);
        }
    }
}
