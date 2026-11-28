package com.mtfm.deadman.system.support;

import java.util.List;

/**
 * 客户端字典缓存键。与 {@code DictAdminService#listEnabled} 的过滤规则保持一致。
 */
public final class DictCacheKeys {

    private DictCacheKeys() {
    }

    /**
     * 去掉空白编码并按出现顺序去重。
     *
     * @param groupCodes 原始字典组编码，可为 null
     * @return 规范化后的编码；无有效编码时为空列表，表示全部启用组
     */
    public static List<String> normalize(List<String> groupCodes) {
        if (groupCodes == null || groupCodes.isEmpty()) {
            return List.of();
        }
        return groupCodes.stream()
                .filter(code -> code != null && !code.isBlank())
                .map(String::trim)
                .distinct()
                .toList();
    }

    /**
     * 生成 Spring Cache 键。
     *
     * @param groupCodes 原始字典组编码
     * @return 全部启用组为 {@code ALL}，否则为按顺序去重后的编码
     */
    public static String of(List<String> groupCodes) {
        List<String> codes = normalize(groupCodes);
        return codes.isEmpty() ? "ALL" : String.join("\n", codes);
    }
}
