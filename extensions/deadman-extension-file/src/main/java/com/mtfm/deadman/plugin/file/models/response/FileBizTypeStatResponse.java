package com.mtfm.deadman.plugin.file.models.response;

/**
 * 文件业务分类及文件数量，供管理端目录树展示。
 *
 * @param bizType 业务分类标识
 * @param count   该分类下未删除文件数
 */
public record FileBizTypeStatResponse(
        String bizType,
        long count) {
}
