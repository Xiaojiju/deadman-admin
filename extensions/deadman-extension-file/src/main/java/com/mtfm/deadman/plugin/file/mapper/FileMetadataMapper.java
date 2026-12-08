package com.mtfm.deadman.plugin.file.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mtfm.deadman.plugin.file.entity.FileMetadata;
import com.mtfm.deadman.plugin.file.models.response.FileBizTypeSizeStatResponse;
import com.mtfm.deadman.plugin.file.models.response.FileBizTypeStatResponse;

/**
 * 文件元数据 Mapper。
 */
@Mapper
public interface FileMetadataMapper extends BaseMapper<FileMetadata> {

    /**
     * 按业务分类聚合未删除文件数量。
     *
     * @return 分类与数量列表
     */
    @Select("""
            SELECT biz_type AS bizType, COUNT(1) AS count
            FROM plugin_file_metadata
            WHERE is_deleted = 0
              AND biz_type IS NOT NULL
              AND biz_type <> ''
            GROUP BY biz_type
            ORDER BY biz_type ASC
            """)
    List<FileBizTypeStatResponse> countGroupByBizType();

    /**
     * 按业务分类聚合未删除文件数量与占用字节。
     *
     * @return 分类、数量与字节数列表
     */
    @Select("""
            SELECT biz_type AS bizType,
                   COUNT(1) AS count,
                   COALESCE(SUM(size_bytes), 0) AS totalSizeBytes
            FROM plugin_file_metadata
            WHERE is_deleted = 0
              AND biz_type IS NOT NULL
              AND biz_type <> ''
            GROUP BY biz_type
            ORDER BY biz_type ASC
            """)
    List<FileBizTypeSizeStatResponse> sumSizeGroupByBizType();
}
