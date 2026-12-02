package com.mtfm.deadman.component.process.mapper;

import org.apache.ibatis.annotations.Mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mtfm.deadman.component.process.entity.FlowArchive;

/**
 * 流程归档快照 Mapper。
 */
@Mapper
public interface FlowArchiveMapper extends BaseMapper<FlowArchive> {
}
