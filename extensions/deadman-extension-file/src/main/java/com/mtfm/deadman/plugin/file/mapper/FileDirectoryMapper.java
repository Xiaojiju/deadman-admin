package com.mtfm.deadman.plugin.file.mapper;

import org.apache.ibatis.annotations.Mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mtfm.deadman.plugin.file.entity.FileDirectory;

/**
 * 文件目录 Mapper。
 */
@Mapper
public interface FileDirectoryMapper extends BaseMapper<FileDirectory> {
}
