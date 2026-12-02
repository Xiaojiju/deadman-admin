package com.mtfm.deadman.extension.workflow.models.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 办理任务请求。
 *
 * @param decision     决策：APPROVED / REJECTED
 * @param comment      批注
 * @param rejectToNode 退回目标节点编码；仅 REJECTED 时有效，须在节点 rejectTargets 白名单内
 */
public record CompleteTaskRequest(
        @NotBlank
                @Size(max = 32)
                @Pattern(regexp = "(?i)APPROVED|REJECTED", message = "审批决策仅支持 APPROVED 或 REJECTED")
                String decision,
        @Size(max = 2000) String comment,
        @Size(max = 64) String rejectToNode) {

    /**
     * 兼容仅决策+批注的办理请求（无退回目标 → 驳回即终态）。
     *
     * @param decision 决策
     * @param comment  批注
     */
    public CompleteTaskRequest(String decision, String comment) {
        this(decision, comment, null);
    }
}
