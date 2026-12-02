package com.mtfm.deadman.extension.workflow.mapper;

import org.apache.ibatis.annotations.Mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mtfm.deadman.extension.workflow.entity.FlowDefEdge;

/**
 * 流程定义连线 Mapper。
 */
@Mapper
public interface FlowDefEdgeMapper extends BaseMapper<FlowDefEdge> {
}
