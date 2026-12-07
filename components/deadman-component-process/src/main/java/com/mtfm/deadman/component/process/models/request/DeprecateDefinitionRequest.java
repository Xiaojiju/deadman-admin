package com.mtfm.deadman.component.process.models.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * 下线已发布流程定义。
 *
 * @param strategy 在途处理策略：SMOOTH 平滑过渡，MIGRATE 迁移到另一已发布版本
 */
public record DeprecateDefinitionRequest(
        @NotBlank @Pattern(regexp = "SMOOTH|MIGRATE") String strategy) {
}
