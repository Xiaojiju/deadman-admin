package com.mtfm.deadman.system.dto.role;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 批量绑定或解绑角色用户。
 *
 * @param userIds     用户 ID 列表
 * @param notifyUsers 是否通知相关人员（JSON 字段名 notify；无站内信编排时仅记日志）
 * @param writeAudit  是否写入操作审计
 */
public record BatchRoleUsersRequest(
        @NotEmpty(message = "请选择用户") @Size(max = 200, message = "单次最多操作 200 个用户") List<Long> userIds,
        @JsonProperty("notify") Boolean notifyUsers,
        Boolean writeAudit) {
}
