package com.mtfm.deadman.security.support;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.util.StringUtils;

/**
 * 从请求中解析客户端 IP，供最后登录节点记录使用。不会编造占位地址。
 */
public final class ClientIpAddresses {

    private ClientIpAddresses() {
    }

    /**
     * 解析客户端 IP。优先取 X-Forwarded-For 的首个地址，其次 X-Real-IP，最后是远端地址。
     *
     * @param request HTTP 请求
     * @return 可记录的 IP；无法解析时返回 null
     */
    public static String resolve(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String forwarded = firstValid(request.getHeader("X-Forwarded-For"));
        if (forwarded != null) {
            String first = forwarded.split(",")[0].trim();
            if (isValid(first)) {
                return truncate(first);
            }
        }
        String realIp = firstValid(request.getHeader("X-Real-IP"));
        if (realIp != null) {
            return truncate(realIp);
        }
        String remote = request.getRemoteAddr();
        return isValid(remote) ? truncate(remote) : null;
    }

    private static String firstValid(String value) {
        return isValid(value) ? value.trim() : null;
    }

    private static boolean isValid(String value) {
        return StringUtils.hasText(value) && !"unknown".equalsIgnoreCase(value.trim());
    }

    private static String truncate(String value) {
        return value.length() <= 64 ? value : value.substring(0, 64);
    }
}
