package com.mtfm.deadman.plugin.file.models.response;

/**
 * 按业务分类汇总文件数量与占用字节。
 *
 * @param bizType        业务分类标识
 * @param count          文件数量
 * @param totalSizeBytes 占用总字节数
 */
public record FileBizTypeSizeStatResponse(
        String bizType,
        long count,
        long totalSizeBytes) {
}
