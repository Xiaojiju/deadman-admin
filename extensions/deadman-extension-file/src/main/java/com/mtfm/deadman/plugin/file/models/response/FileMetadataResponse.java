package com.mtfm.deadman.plugin.file.models.response;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 文件元数据视图。
 *
 * @param id                   文件主键
 * @param fileCode             文件编码
 * @param originalFilename     原始文件名
 * @param contentType          MIME 类型
 * @param sizeBytes            文件大小（字节）
 * @param providerId           存储 Provider 标识
 * @param accessUrl            可直接访问的 URL（按存储 Provider 动态生成，签名链每次刷新）
 * @param bizType              业务分类
 * @param uploaderUserId       上传人用户 ID
 * @param uploaderNickname     上传人展示名（昵称优先，服务端批量补全）
 * @param accessLevel          访问密级 L1–L4
 * @param watermarkEnabled     是否启用动态水印
 * @param lockCopy             历史字段；禁复制策略已下线，固定为 false
 * @param siemAudit            SIEM 审计推送；服务端恒为 true
 * @param allowedDepartmentIds L3 允许部门 ID 列表
 * @param allowedRoleIds       L4 允许角色 ID 列表
 * @param createTime           创建时间
 */
public record FileMetadataResponse(
        Long id,
        String fileCode,
        String originalFilename,
        String contentType,
        Long sizeBytes,
        String providerId,
        String accessUrl,
        String bizType,
        Long uploaderUserId,
        String uploaderNickname,
        String accessLevel,
        boolean watermarkEnabled,
        boolean lockCopy,
        boolean siemAudit,
        List<Long> allowedDepartmentIds,
        List<Long> allowedRoleIds,
        LocalDateTime createTime) {
}
