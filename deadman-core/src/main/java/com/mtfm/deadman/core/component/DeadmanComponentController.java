package com.mtfm.deadman.core.component;

import com.mtfm.deadman.common.result.Result;
import com.mtfm.deadman.core.component.models.response.DeadmanComponentResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.info.BuildProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 组件目录 API：告知客户端当前服务端已装配哪些 components 模块。
 */
@RestController
@RequestMapping("/api/components")
@RequiredArgsConstructor
public class DeadmanComponentController {

    private final DeadmanComponentCatalogService deadmanComponentCatalogService;

    private final ObjectProvider<BuildProperties> buildProperties;

    @Value("${deadman.about.developer:MTFM}")
    private String developer;

    @Value("${deadman.about.description:提供组织管理、角色授权、消息通知和可插拔业务组件的企业管理平台。}")
    private String description;

    @Value("${deadman.about.developer-description:负责 deadman-admin 的开发与维护。}")
    private String developerDescription;

    @GetMapping("/about")
    public Result<SystemAbout> about() {
        BuildProperties build = buildProperties.getIfAvailable();
        return Result.ok(new SystemAbout("deadman-admin", build == null ? null : build.getVersion(),
                developer, description, developerDescription));
    }

    public record SystemAbout(String name, String version, String developer, String description,
                              String developerDescription) {
    }

    /**
     * 获取已装配组件列表（无需认证）。
     *
     * @return 组件目录
     */
    @GetMapping
    public Result<List<DeadmanComponentResponse>> listComponents() {
        return Result.ok(deadmanComponentCatalogService.listComponents());
    }
}
