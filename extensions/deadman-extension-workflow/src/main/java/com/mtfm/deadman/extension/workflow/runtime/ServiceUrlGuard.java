package com.mtfm.deadman.extension.workflow.runtime;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.config.WorkflowPluginProperties;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;

import lombok.RequiredArgsConstructor;

/**
 * SERVICE 出站 URL 防 SSRF：白名单优先；白名单为空时拒绝内网/回环/链路本地。
 */
@Component
@RequiredArgsConstructor
public class ServiceUrlGuard {

    private final WorkflowPluginProperties properties;

    /**
     * 校验已解析的 URI（发布期 / 运行期）。
     *
     * @param uri     目标
     * @param dslMode true 抛 DSL 异常
     */
    public void assertAllowed(URI uri, boolean dslMode) {
        if (uri == null) {
            throw fail(dslMode, "SERVICE url 非法");
        }
        String host = uri.getHost() == null ? "" : uri.getHost().trim().toLowerCase(Locale.ROOT);
        if (!StringUtils.hasText(host)) {
            throw fail(dslMode, "SERVICE url 缺少 host");
        }
        Set<String> allowlist = normalizedAllowlist();
        boolean allowPrivate = properties.getService().isAllowPrivateHosts();
        if (!allowlist.isEmpty()) {
            if (!allowlist.contains(host)) {
                throw fail(dslMode, "SERVICE 目标不在白名单: " + host);
            }
        } else if (!allowPrivate && isPrivateHostLiteral(host)) {
            throw fail(dslMode, "SERVICE 不允许指向内网地址: " + host);
        }
        // 白名单命中后仍解析，防 DNS 重绑定到内网
        try {
            for (InetAddress address : InetAddress.getAllByName(host)) {
                if (isBlockedAddress(address) && !allowPrivate) {
                    throw fail(dslMode, "SERVICE 不允许指向内网地址: " + host);
                }
            }
        } catch (UnknownHostException ex) {
            throw fail(dslMode, "SERVICE 无法解析 host: " + host);
        }
    }

    /**
     * 运行期对出站 URL 再校验（防队列写入后配置变更 / DNS 重绑定）。
     *
     * @param url 出站 URL
     */
    public void assertAllowedUrl(String url) {
        if (!StringUtils.hasText(url)) {
            throw fail(false, "SERVICE url 为空");
        }
        try {
            assertAllowed(URI.create(url.trim()), false);
        } catch (IllegalArgumentException ex) {
            throw fail(false, "SERVICE url 非法");
        }
    }

    private Set<String> normalizedAllowlist() {
        Set<String> out = new LinkedHashSet<>();
        for (String raw : properties.getService().getAllowedHosts()) {
            if (StringUtils.hasText(raw)) {
                out.add(raw.trim().toLowerCase(Locale.ROOT));
            }
        }
        return out;
    }

    /**
     * 主机名/字面量是否像内网（静态字符检查）。
     */
    static boolean isPrivateHostLiteral(String host) {
        if (!StringUtils.hasText(host)) {
            return true;
        }
        String h = host.toLowerCase(Locale.ROOT);
        if ("localhost".equals(h) || h.endsWith(".localhost") || "0.0.0.0".equals(h)) {
            return true;
        }
        if (h.startsWith("127.")
                || h.startsWith("10.")
                || h.startsWith("192.168.")
                || h.startsWith("169.254.")) {
            return true;
        }
        if (h.startsWith("172.")) {
            String[] parts = h.split("\\.");
            if (parts.length >= 2) {
                try {
                    int second = Integer.parseInt(parts[1]);
                    return second >= 16 && second <= 31;
                } catch (NumberFormatException ignored) {
                    return false;
                }
            }
        }
        return h.equals("::1")
                || h.startsWith("fc")
                || h.startsWith("fd")
                || h.startsWith("fe80");
    }

    private static boolean isBlockedAddress(InetAddress address) {
        return address.isAnyLocalAddress()
                || address.isLoopbackAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isMulticastAddress();
    }

    private static BusinessException fail(boolean dslMode, String detail) {
        if (dslMode) {
            return new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_DSL_INVALID,
                    "result.WORKFLOW_DSL_INVALID",
                    "流程 DSL 校验失败：" + detail,
                    detail);
        }
        return new BusinessException(
                WorkflowErrorCodes.WORKFLOW_SERVICE_INVOKE_FAILED,
                "result.WORKFLOW_SERVICE_INVOKE_FAILED",
                "服务节点调用失败：" + detail,
                detail);
    }
}
