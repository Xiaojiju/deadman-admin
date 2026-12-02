package com.mtfm.deadman.extension.workflow.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mtfm.deadman.extension.workflow.entity.FlowVar;

/**
 * 流程变量 Mapper。
 */
@Mapper
public interface FlowVarMapper extends BaseMapper<FlowVar> {

    /**
     * 原子 upsert（依赖 uk_flow_var_key）。
     *
     * @param row 变量行（须预分配 id；node_code 空串表示 INSTANCE）
     * @return 影响行数
     */
    @Insert("""
            INSERT INTO flow_var (id, instance_id, var_key, var_value, scope, node_code, is_deleted, create_time, update_time)
            VALUES (#{id}, #{instanceId}, #{varKey}, #{varValue}, #{scope}, #{nodeCode}, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
            ON DUPLICATE KEY UPDATE
                var_value = VALUES(var_value),
                update_time = CURRENT_TIMESTAMP,
                is_deleted = 0
            """)
    int upsert(FlowVar row);
}
