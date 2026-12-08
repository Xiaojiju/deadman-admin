package com.mtfm.deadman.plugin.file.models.response;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 文件目录节点（含统计与路径展示）。
 *
 * @param id                   目录主键
 * @param dirCode              目录编码（bizType）
 * @param dirName              目录显示名称
 * @param parentId             上级目录 ID；根级为 null
 * @param remark               用途说明
 * @param systemBuiltin        是否系统默认目录（不可删除）
 * @param policyMode           权限策略：INHERIT / CUSTOM
 * @param accessLevel          本节点配置的密级（可能为空）
 * @param effectiveLevel       解析后的有效密级（含继承）
 * @param allowedDepartmentIds L3 允许部门 ID 列表
 * @param allowedRoleIds       L4 允许角色 ID 列表
 * @param inheritWatermark     是否默认继承水印与审计
 * @param sortOrder            同级排序
 * @param fileCount            该目录编码下文件数量（不含子孙）
 * @param childDirectoryCount  直接子目录数量
 * @param totalSizeBytes       该目录编码下文件占用字节（不含子孙）
 * @param pathLabel            展示路径，如「/ 文档库 / 专项」
 * @param createTime           创建时间
 * @param updateTime           更新时间
 */
public record FileDirectoryResponse(
        Long id,
        String dirCode,
        String dirName,
        Long parentId,
        String remark,
        boolean systemBuiltin,
        String policyMode,
        String accessLevel,
        String effectiveLevel,
        List<Long> allowedDepartmentIds,
        List<Long> allowedRoleIds,
        boolean inheritWatermark,
        int sortOrder,
        long fileCount,
        long childDirectoryCount,
        long totalSizeBytes,
        String pathLabel,
        LocalDateTime createTime,
        LocalDateTime updateTime) {
}
