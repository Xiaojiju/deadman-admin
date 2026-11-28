package com.mtfm.deadman.system.dto.dict;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 刷新字典缓存。
 *
 * @param scope 作用域：single 当前组 / all 全量；null 视为 all
 * @param groupCode 单组刷新时的字典组编码
 * @param publishMq 是否同时发布 MQ 广播；null 视为 true
 */
public record RefreshDictCacheRequest(
        @Pattern(regexp = "^(single|all)$", message = "刷新作用域仅支持 single 或 all") String scope,
        @Size(max = 64) String groupCode,
        Boolean publishMq) {
}
