package com.mtfm.deadman.plugin.file.models.params;

import com.mtfm.deadman.common.page.PageParam;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 文件元数据分页查询：通用分页 + 业务筛选。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class FilePageQuery extends PageParam {

    /** 关键词（匹配原始文件名 / 文件编码） */
    private String keyword;

    /** 业务分类，精确匹配 */
    private String bizType;

    /**
     * MIME 前缀过滤，例如 {@code image/}、{@code application/pdf}；
     * 也可传扩展名语义别名 {@code image}、{@code pdf}、{@code zip}。
     */
    private String contentType;
}
