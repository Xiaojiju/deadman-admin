package com.mtfm.deadman.system.service;

import com.mtfm.deadman.common.constants.CacheNames;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Component;

/**
 * 用户资料缓存失效。由场景在写完资料、账号或组织后调用，避免各处自己拼缓存键。
 */
@Component
public class UserProfileCache {

    /**
     * 按用户编码失效资料缓存。
     *
     * @param userCode 用户编码
     */
    @CacheEvict(value = CacheNames.USER_PROFILE, key = "#userCode")
    public void evict(String userCode) {
        // 由 Spring Cache 按注解失效
    }
}
