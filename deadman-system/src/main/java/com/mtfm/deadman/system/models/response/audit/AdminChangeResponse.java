package com.mtfm.deadman.system.models.response.audit;

import java.time.LocalDateTime;

/**
 * 管理端变更审计记录。
 *
 * @param id               主键
 * @param resourceType     资源类型
 * @param resourceName     资源名称
 * @param resourceCode     资源编码
 * @param actor            操作人标识（通常为 userCode；系统任务为 system）
 * @param actorNickname    操作人昵称（解析自用户表；未命中时可为 null）
 * @param actorAvatarFileId 操作人头像文件 ID
 * @param ip               来源 IP
 * @param client           客户端标识
 * @param action           动作
 * @param changesJson      变更明细 JSON
 * @param createTime       创建时间
 */
public record AdminChangeResponse(
        Long id,
        String resourceType,
        String resourceName,
        String resourceCode,
        String actor,
        String actorNickname,
        Long actorAvatarFileId,
        String ip,
        String client,
        String action,
        String changesJson,
        LocalDateTime createTime) {
}
