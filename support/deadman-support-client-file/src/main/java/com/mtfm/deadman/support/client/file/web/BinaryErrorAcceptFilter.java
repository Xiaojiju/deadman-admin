package com.mtfm.deadman.support.client.file.web;

import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerExecutionChain;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * 标了 {@link BinaryErrorResponse} 的接口，请求头 Accept 只接受图片等非 JSON 类型（例如 {@code image/*}）时，
 * 错误 JSON 原本写不出来，会变成 500 空响应。这里在进入 DispatcherServlet 之前把 Accept 换成 JSON，
 * 后面的异常处理和 {@link BinaryErrorStatusAdvice} 照常工作。Accept 本来就能接受 JSON 时不介入。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class BinaryErrorAcceptFilter extends OncePerRequestFilter {

    private final RequestMappingHandlerMapping handlerMapping;

    /**
     * @param handlerMapping 控制器映射，用来判断当前请求是不是二进制错误接口
     */
    public BinaryErrorAcceptFilter(RequestMappingHandlerMapping handlerMapping) {
        this.handlerMapping = handlerMapping;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return acceptsJson(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (!binaryErrorEndpoint(request)) {
            filterChain.doFilter(request, response);
            return;
        }
        filterChain.doFilter(new JsonAcceptRequest(request), response);
    }

    private boolean binaryErrorEndpoint(HttpServletRequest request) throws ServletException {
        HandlerExecutionChain chain;
        try {
            chain = handlerMapping.getHandler(request);
        } catch (Exception ex) {
            throw new ServletException("无法判断请求是否需要改写 Accept", ex);
        }
        return chain != null && chain.getHandler() instanceof HandlerMethod handlerMethod
                && handlerMethod.hasMethodAnnotation(BinaryErrorResponse.class);
    }

    private static boolean acceptsJson(HttpServletRequest request) {
        Enumeration<String> values = request.getHeaders(HttpHeaders.ACCEPT);
        if (values == null || !values.hasMoreElements()) {
            return true;
        }
        while (values.hasMoreElements()) {
            try {
                for (MediaType type : MediaType.parseMediaTypes(values.nextElement())) {
                    if (type.isCompatibleWith(MediaType.APPLICATION_JSON)) {
                        return true;
                    }
                }
            } catch (RuntimeException ignored) {
                // Accept 写坏了：按不接受 JSON 处理
            }
        }
        return false;
    }

    /**
     * 只把 Accept 换成 application/json，其余照旧。
     */
    private static final class JsonAcceptRequest extends HttpServletRequestWrapper {

        JsonAcceptRequest(HttpServletRequest request) {
            super(request);
        }

        @Override
        public String getHeader(String name) {
            return HttpHeaders.ACCEPT.equalsIgnoreCase(name) ? MediaType.APPLICATION_JSON_VALUE : super.getHeader(name);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
            return HttpHeaders.ACCEPT.equalsIgnoreCase(name)
                    ? Collections.enumeration(List.of(MediaType.APPLICATION_JSON_VALUE))
                    : super.getHeaders(name);
        }
    }
}
