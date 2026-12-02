package com.mtfm.deadman.extension.workflow.mapper;

import org.apache.ibatis.annotations.Mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mtfm.deadman.extension.workflow.entity.FlowDefNode;

/**
 * 流程定义节点 Mapper。
 */
@Mapper
public interface FlowDefNodeMapper extends BaseMapper<FlowDefNode> {
}
