package com.mtfm.deadman.system.dto.org;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;

import java.util.List;

/**
 * 覆盖式替换职位在职人员请求。
 *
 * <p>优先使用 {@code assignments}；为空时回退 {@code userIds}（兼容旧客户端，按主职/即刻生效处理）。
 *
 * @param assignments  分配明细列表，可空
 * @param userIds      用户 ID 列表，可空（兼容旧客户端）
 * @param notifyUsers  是否通知相关人员（JSON 字段名 notify；无站内信编排时仅记日志）
 * @param writeAudit   是否写入操作审计
 */
public record ReplacePositionUsersRequest(
        @Valid List<PositionAssignmentItem> assignments,
        List<Long> userIds,
        @JsonProperty("notify") Boolean notifyUsers,
        Boolean writeAudit) {
}
