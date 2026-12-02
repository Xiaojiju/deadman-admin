package com.mtfm.deadman.extension.workflow.runtime;

import java.net.http.HttpClient;
import java.time.Duration;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.entity.FlowDefNode;
import com.mtfm.deadman.extension.workflow.entity.FlowInstance;
import com.mtfm.deadman.extension.workflow.entity.FlowOutbox;
import com.mtfm.deadman.extension.workflow.spi.WorkflowServiceInvoker;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;

import lombok.extern.slf4j.Slf4j;

/**
 * 默认 HTTP 调用：复用客户端，固定连接超时，按出站配置读超时。
 */
@Slf4j
public class HttpWorkflowServiceInvoker implements WorkflowServiceInvoker {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final int RESPONSE_BODY_LIMIT = 1_048_576;

    private final ServiceUrlGuard serviceUrlGuard;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .build();

    /**
     * @param serviceUrlGuard 出站 URL 防 SSRF
     */
    public HttpWorkflowServiceInvoker(ServiceUrlGuard serviceUrlGuard) {
        this.serviceUrlGuard = serviceUrlGuard;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String invoke(FlowInstance instance, FlowDefNode node, FlowOutbox outbox) {
        serviceUrlGuard.assertAllowedUrl(outbox.getUrl());
        int timeout = outbox.getTimeoutMs() == null || outbox.getTimeoutMs() < 1
                ? 5000
                : outbox.getTimeoutMs();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofMillis(timeout));
        RestClient client = RestClient.builder().requestFactory(requestFactory).build();
        String method = ServiceHttpMethods.normalizeOrNull(outbox.getMethod());
        if (method == null) {
            method = "POST";
        }
        if (!ServiceHttpMethods.ALLOWED.contains(method)) {
            throw invokeFailed("不支持的 HTTP 方法: " + outbox.getMethod());
        }
        try {
            ResponseEntity<String> response;
            if ("GET".equals(method)) {
                response = client.get()
                        .uri(outbox.getUrl())
                        .retrieve()
                        .toEntity(String.class);
            } else {
                response = client.method(org.springframework.http.HttpMethod.valueOf(method))
                        .uri(outbox.getUrl())
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(outbox.getRequestBody() == null ? "{}" : outbox.getRequestBody())
                        .retrieve()
                        .toEntity(String.class);
            }
            log.info(
                    "SERVICE Webhook 成功: node={}, instanceId={}, url={}, method={}",
                    node.getNodeCode(),
                    instance.getId(),
                    outbox.getUrl(),
                    method);
            return truncate(response.getBody());
        } catch (RestClientResponseException ex) {
            log.warn(
                    "SERVICE Webhook 非 2xx: node={}, status={}, body={}",
                    node.getNodeCode(),
                    ex.getStatusCode().value(),
                    ex.getResponseBodyAsString());
            throw invokeFailed(
                    "HTTP " + ex.getStatusCode().value() + ": " + node.getNodeCode());
        } catch (RestClientException | IllegalArgumentException ex) {
            log.warn(
                    "SERVICE Webhook 调用异常: node={}, url={}, msg={}",
                    node.getNodeCode(),
                    outbox.getUrl(),
                    ex.getMessage());
            throw invokeFailed("调用异常: " + node.getNodeCode());
        }
    }

    private static String truncate(String body) {
        if (!StringUtils.hasText(body) || body.length() <= RESPONSE_BODY_LIMIT) {
            return body;
        }
        return body.substring(0, RESPONSE_BODY_LIMIT);
    }

    private static BusinessException invokeFailed(String detail) {
        return new BusinessException(
                WorkflowErrorCodes.WORKFLOW_SERVICE_INVOKE_FAILED,
                "result.WORKFLOW_SERVICE_INVOKE_FAILED",
                "服务节点调用失败：" + detail,
                detail);
    }
}
