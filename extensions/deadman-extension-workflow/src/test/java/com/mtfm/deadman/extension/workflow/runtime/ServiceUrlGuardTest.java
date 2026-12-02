package com.mtfm.deadman.extension.workflow.runtime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.config.WorkflowPluginProperties;

/**
 * SERVICE URL 防 SSRF。
 */
class ServiceUrlGuardTest {

    @Test
    void rejectsPrivateHostsWhenAllowlistEmpty() {
        ServiceUrlGuard guard = new ServiceUrlGuard(new WorkflowPluginProperties());
        assertThrows(BusinessException.class, () -> guard.assertAllowed(URI.create("http://127.0.0.1/x"), true));
        assertThrows(BusinessException.class, () -> guard.assertAllowed(URI.create("http://10.1.2.3/x"), true));
        assertThrows(BusinessException.class, () -> guard.assertAllowed(URI.create("http://169.254.169.254/"), true));
        assertTrue(ServiceUrlGuard.isPrivateHostLiteral("172.16.0.1"));
        assertTrue(ServiceUrlGuard.isPrivateHostLiteral("localhost"));
    }

    @Test
    void allowlistStillBlocksPrivateUnlessEnabled() {
        WorkflowPluginProperties properties = new WorkflowPluginProperties();
        properties.getService().setAllowedHosts(List.of("127.0.0.1"));
        ServiceUrlGuard guard = new ServiceUrlGuard(properties);
        assertThrows(BusinessException.class, () -> guard.assertAllowed(URI.create("http://127.0.0.1:9/hook"), true));
        assertThrows(BusinessException.class, () -> guard.assertAllowed(URI.create("http://evil.example/"), true));
    }

    @Test
    void allowlistWithAllowPrivateHostsPermitsLoopback() {
        WorkflowPluginProperties properties = new WorkflowPluginProperties();
        properties.getService().setAllowedHosts(List.of("127.0.0.1", "localhost"));
        properties.getService().setAllowPrivateHosts(true);
        ServiceUrlGuard guard = new ServiceUrlGuard(properties);
        assertDoesNotThrow(() -> guard.assertAllowed(URI.create("http://127.0.0.1:9/hook"), true));
        assertDoesNotThrow(() -> guard.assertAllowed(URI.create("http://localhost:9/hook"), true));
        assertThrows(BusinessException.class, () -> guard.assertAllowed(URI.create("http://evil.example/"), true));
    }
}
