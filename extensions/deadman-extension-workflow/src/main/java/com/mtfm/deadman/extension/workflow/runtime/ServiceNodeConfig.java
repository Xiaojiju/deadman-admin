package com.mtfm.deadman.extension.workflow.runtime;

import java.util.List;
import java.util.Map;

/**
 * SERVICE 节点 Webhook 配置。
 *
 * @param url        回调地址（http/https）
 * @param method     HTTP 方法
 * @param timeoutMs  超时毫秒；空则使用插件默认
 * @param request    请求体模板（Map；空则使用默认信封）；字符串值支持 {@code ${varKey}}
 * @param outputAs   响应提取后写入的 INSTANCE 变量键；空则仅写 NODE.serviceResponse
 * @param outputPath 响应 JSON 点路径（如 {@code data} / {@code data.amount}）；空则取整段响应
 * @param shareVars  默认信封显式分享的变量键；空则默认信封不含 vars
 */
public record ServiceNodeConfig(
        String url,
        String method,
        Integer timeoutMs,
        Map<String, Object> request,
        String outputAs,
        String outputPath,
        List<String> shareVars) {
}
