package com.mtfm.deadman.plugin.file.models.response;

/**
 * L1 公开阅读文件的免密分享链接。
 *
 * @param fileId    文件主键
 * @param fileCode  对外文件编码（公开链接路径段）
 * @param publicUrl 可匿名访问的公开下载地址（已尽量绝对化）
 */
public record FilePublicLinkResponse(Long fileId, String fileCode, String publicUrl) {
}
