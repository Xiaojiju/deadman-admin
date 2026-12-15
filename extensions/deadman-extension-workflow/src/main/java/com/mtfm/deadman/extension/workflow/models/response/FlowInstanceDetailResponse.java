package com.mtfm.deadman.extension.workflow.models.response;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 流程实例详情（含任务时间轴与表单展示字段）。
 *
 * @param id              实例 ID
 * @param definitionId    定义 ID
 * @param defKey          定义键
 * @param defVersion      定义版本
 * @param defTitle        流程标题
 * @param bizNo           业务流水号
 * @param status          实例状态
 * @param starterUserId   发起人 ID
 * @param starterNickname 发起人昵称
 * @param currentNodeCode 当前节点
 * @param formJson        表单 JSON（原始）
 * @param formFields      表单展示字段（已按 ID 解析）
 * @param startedAt       发起时间
 * @param endedAt         结束时间
 * @param timeline        任务时间轴
 */
public record FlowInstanceDetailResponse(
        Long id,
        Long definitionId,
        String defKey,
        Integer defVersion,
        String defTitle,
        String bizNo,
        String status,
        Long starterUserId,
        String starterNickname,
        String currentNodeCode,
        String formJson,
        List<FlowFormFieldView> formFields,
        LocalDateTime startedAt,
        LocalDateTime endedAt,
        List<FlowTaskResponse> timeline) {
}
