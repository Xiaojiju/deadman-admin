package com.mtfm.deadman.extension.workflow.runtime;

import java.util.Locale;
import java.util.Set;

/**
 * SERVICE 节点允许的 HTTP 方法白名单（解析器与调用器共用）。
 */
public final class ServiceHttpMethods {

    /** 允许的方法 */
    public static final Set<String> ALLOWED = Set.of("POST", "GET");

    private ServiceHttpMethods() {
    }

    /**
     * 规范化并校验方法。
     *
     * @param raw 原始方法
     * @return 大写方法；非法返回 null
     */
    public static String normalizeOrNull(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String method = raw.trim().toUpperCase(Locale.ROOT);
        return ALLOWED.contains(method) ? method : null;
    }
}
