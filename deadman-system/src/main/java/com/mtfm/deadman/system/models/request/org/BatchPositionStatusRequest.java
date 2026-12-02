package com.mtfm.deadman.system.models.request.org;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 批量更新职位启用状态。
 *
 * @param ids     职位 ID 列表
 * @param enabled true 启用，false 停用
 */
public record BatchPositionStatusRequest(
    @NotEmpty(message = "请选择职位") @Size(max = 200, message = "单次最多更新 200 个职位") List<Long> ids,
    @NotNull(message = "启用状态不能为空") Boolean enabled) {
}
