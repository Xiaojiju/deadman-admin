package com.mtfm.deadman.security.models.response.auth;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 认证令牌响应
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthTokenResponse {

    /** 访问令牌 */
    private String accessToken;
    /** 刷新令牌（同时写入 HttpOnly Cookie，供无感刷新） */
    private String refreshToken;
    /** 令牌类型 */
    private String tokenType;
    /** Access Token 过期时间（秒） */
    private Long expiresIn;
    /** Refresh Token 过期时间（秒） */
    private Long refreshExpiresIn;
    /** 用户编码 */
    private String userCode;
    /** 用户昵称 */
    private String nickname;
    /** 最后登录时间（含本次成功登录） */
    private LocalDateTime lastLoginTime;
    /** 最后登录节点 IP（含本次成功登录） */
    private String lastLoginIp;
}
