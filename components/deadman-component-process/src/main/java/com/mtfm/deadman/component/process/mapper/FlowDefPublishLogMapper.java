package com.mtfm.deadman.component.process.mapper;

import org.apache.ibatis.annotations.Mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mtfm.deadman.component.process.entity.FlowDefPublishLog;

/**
 * 流程发布审计 Mapper。
 */
@Mapper
public interface FlowDefPublishLogMapper extends BaseMapper<FlowDefPublishLog> {
}
