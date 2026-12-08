package com.mtfm.deadman.plugin.file.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;

/**
 * L1 公开文件匿名下载安全链：放行 {@code GET /api/public/files/**}。
 */
@Configuration
@ConditionalOnClass(SecurityFilterChain.class)
public class FilePublicSecurityConfiguration {

    /**
     * 公开直链安全链，优先级高于管理端 /api/** 链。
     *
     * @param http HttpSecurity
     * @return 过滤链
     * @throws Exception 配置异常
     */
    @Bean
    @Order(16)
    SecurityFilterChain filePublicAccessFilterChain(HttpSecurity http) throws Exception {
        http.securityMatcher("/api/public/files/**")
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth.requestMatchers(HttpMethod.GET, "/api/public/files/**")
                        .permitAll()
                        .anyRequest()
                        .denyAll());
        return http.build();
    }
}
