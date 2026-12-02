package com.mtfm.deadman.component.openauth.models.response;

/**
 * 轮换开放应用密钥结果。
 *
 * @param appId        AppId
 * @param clientSecret 新密钥明文（仅展示一次）
 */
public record RotateOpenAppSecretResultResponse(String appId, String clientSecret) {
}
