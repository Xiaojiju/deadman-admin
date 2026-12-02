package com.mtfm.deadman.extension.workflow.mapper;

import org.apache.ibatis.annotations.Mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mtfm.deadman.extension.workflow.entity.FlowDefinition;

/**
 * 流程定义 Mapper。
 */
@Mapper
public interface FlowDefinitionMapper extends BaseMapper<FlowDefinition> {
}
