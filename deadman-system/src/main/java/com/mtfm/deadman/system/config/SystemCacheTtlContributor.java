package com.mtfm.deadman.system.config;

import com.mtfm.deadman.common.constants.CacheNames;
import com.mtfm.deadman.common.spi.CacheTtlContributor;
import com.mtfm.deadman.common.spi.NamedCacheTtl;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

/**
 * 系统模块缓存过期时间。客户端字典目录 10 分钟，避免永久缓存。
 */
@Component
public class SystemCacheTtlContributor implements CacheTtlContributor {

    private static final Duration DICT_CATALOG_TTL = Duration.ofMinutes(10);

    /**
     * 贡献系统模块命名缓存 TTL。
     *
     * @return 字典目录缓存
     */
    @Override
    public List<NamedCacheTtl> contribute() {
        return List.of(new NamedCacheTtl(CacheNames.DICT_CATALOG, DICT_CATALOG_TTL));
    }
}
