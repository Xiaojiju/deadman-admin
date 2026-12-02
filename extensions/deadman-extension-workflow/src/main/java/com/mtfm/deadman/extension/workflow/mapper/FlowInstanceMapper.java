package com.mtfm.deadman.extension.workflow.mapper;

import org.apache.ibatis.annotations.Mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mtfm.deadman.extension.workflow.entity.FlowInstance;

/**
 * 流程实例 Mapper。
 */
@Mapper
public interface FlowInstanceMapper extends BaseMapper<FlowInstance> {
}
