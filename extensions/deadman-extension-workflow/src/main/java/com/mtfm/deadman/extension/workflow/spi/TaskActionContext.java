package com.mtfm.deadman.extension.workflow.spi;

/**
 * 任务侧动作统一入参。
 *
 * @param taskId     任务 ID
 * @param operatorId 操作人
 * @param payload    动作请求体（可空；各动作自行转型）
 */
public record TaskActionContext(Long taskId, Long operatorId, Object payload) {
}
